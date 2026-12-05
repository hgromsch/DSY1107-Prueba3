package cl.duoc.talleres360.analitica;

import cl.duoc.talleres360.analitica.repository.EventoFallidoRepository;
import cl.duoc.talleres360.analitica.service.AnaliticaService;
import cl.duoc.talleres360.analitica.service.AnaliticaService.HechoSolicitud;
import cl.duoc.talleres360.analitica.repository.MetricaTallerRepository;
import cl.duoc.talleres360.analitica.streaming.evento.OcupacionTallerDTO;
import cl.duoc.talleres360.analitica.streaming.evento.SolicitudEventoDTO;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;

/**
 * Flujo completo contra un broker Kafka real (embebido, con los mismos 4
 * tópicos de 3 particiones):
 *  1. un evento válido del stream de solicitudes actualiza la métrica y
 *     produce el estado del taller en el tópico compactado de ocupación;
 *  2. un payload que no es JSON va a talleres360.solicitudes.eventos.DLT sin
 *     detener al consumidor, y el monitor lo registra con su causa;
 *  3. un evento inválido no se reintenta y va directo al DLT;
 *  4. un error transitorio (la base de datos falla dos veces) se reintenta
 *     con backoff y el tercer intento lo procesa, sin pasar por el DLT.
 */
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "streaming.reintentos.intervalo-inicial-ms=100",
        "streaming.reintentos.intervalo-maximo-ms=200"
})
@EmbeddedKafka(partitions = 3, topics = {
        "talleres360.solicitudes.eventos", "talleres360.ocupacion.talleres",
        "talleres360.solicitudes.eventos.DLT", "talleres360.ocupacion.talleres.DLT"})
class FlujoKafkaIntegracionTest {

    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private KafkaTemplate<String, SolicitudEventoDTO> kafkaTemplate;
    @Autowired
    private MetricaTallerRepository metricas;
    @Autowired
    private EventoFallidoRepository fallidos;
    @MockitoSpyBean
    private AnaliticaService analitica;

    @Test
    void eventoValido_actualizaMetricaYPublicaOcupacion() {
        Map<String, Object> props = KafkaTestUtils.consumerProps("prueba-ocupacion", "false", broker);
        props.put("auto.offset.reset", "earliest");
        var deserializador = new JsonDeserializer<>(OcupacionTallerDTO.class, false);
        try (Consumer<String, OcupacionTallerDTO> consumidor = new DefaultKafkaConsumerFactory<>(props,
                new StringDeserializer(), deserializador).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumidor, "talleres360.ocupacion.talleres");

            var evento = new SolicitudEventoDTO(UUID.randomUUID().toString(), 1, "SOLICITUD_CREADA", Instant.now(),
                    "prueba", 42L, "Streaming con Kafka", "Cloud", 2, 2, 1L, "PENDIENTE", Instant.now());
            kafkaTemplate.send("talleres360.solicitudes.eventos", "42", evento);

            ConsumerRecord<String, OcupacionTallerDTO> salida =
                    KafkaTestUtils.getSingleRecord(consumidor, "talleres360.ocupacion.talleres", Duration.ofSeconds(20));
            assertThat(salida.key()).isEqualTo("42");
            assertThat(salida.value().pendientes()).isEqualTo(1);
            assertThat(salida.value().demandaPct()).isEqualTo(50);
            assertThat(salida.value().nivelDemanda()).isEqualTo("MEDIA");
            assertThat(salida.value().eventoId()).isEqualTo("ocupacion:" + evento.eventoId());
        }
        assertThat(metricas.findById(42L)).isPresent();
    }

    @Test
    void payloadIlegible_vaAlDltYElConsumidorSigue() {
        var crudo = new KafkaTemplate<>(new DefaultKafkaProducerFactory<String, String>(
                KafkaTestUtils.producerProps(broker), new StringSerializer(), new StringSerializer()));
        crudo.send(new ProducerRecord<>("talleres360.solicitudes.eventos", "99", "esto no es JSON {"));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(fallidos.findAll()).anySatisfy(f -> {
                    assertThat(f.getTopicoDlt()).isEqualTo("talleres360.solicitudes.eventos.DLT");
                    assertThat(f.getTopicoOrigen()).isEqualTo("talleres360.solicitudes.eventos");
                    assertThat(f.getPayload()).contains("esto no es JSON");
                }));

        // El consumidor no quedó trabado: el siguiente evento válido se procesa.
        var siguiente = new SolicitudEventoDTO(UUID.randomUUID().toString(), 1, "TALLER_PUBLICADO", Instant.now(),
                "prueba", 99L, "Taller después del error", "Cloud", 10, 10, null, null, null);
        kafkaTemplate.send("talleres360.solicitudes.eventos", "99", siguiente);
        await().atMost(Duration.ofSeconds(20)).until(() -> metricas.findById(99L).isPresent());
    }

    @Test
    void eventoInvalido_noSeReintentaYVaAlDlt() {
        var invalido = new SolicitudEventoDTO(UUID.randomUUID().toString(), 1, "TIPO_INVENTADO", Instant.now(),
                "prueba", 77L, "Taller", "Cloud", 10, 10, null, null, null);
        kafkaTemplate.send("talleres360.solicitudes.eventos", "77", invalido);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(fallidos.findAll()).anySatisfy(f -> {
                    assertThat(f.getClave()).isEqualTo("77");
                    assertThat(f.getMensajeError()).contains("tipo");
                }));
        assertThat(metricas.findById(77L)).isEmpty();
    }

    @Test
    void errorTransitorio_seReintentaYLuegoSeProcesa() throws Exception {
        var intentos = new AtomicInteger();
        doAnswer(inv -> {
            if (intentos.incrementAndGet() <= 2) {
                throw new DataAccessResourceFailureException("base de datos no disponible (simulado)");
            }
            return inv.callRealMethod();
        }).when(analitica).procesar(argThat((HechoSolicitud h) -> h != null && Long.valueOf(55L).equals(h.tallerId())));

        var evento = new SolicitudEventoDTO(UUID.randomUUID().toString(), 1, "TALLER_PUBLICADO", Instant.now(),
                "prueba", 55L, "Taller con BD intermitente", "Cloud", 10, 10, null, null, null);
        kafkaTemplate.send("talleres360.solicitudes.eventos", "55", evento);

        await().atMost(Duration.ofSeconds(20)).until(() -> metricas.findById(55L).isPresent());
        assertThat(intentos.get()).isEqualTo(3);
        assertThat(fallidos.findAll()).noneMatch(f -> "55".equals(f.getClave()));
    }
}
