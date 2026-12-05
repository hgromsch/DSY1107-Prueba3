package cl.duoc.talleres360.kafkaadmin;

import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.exception.OperacionNoPermitidaException;
import cl.duoc.talleres360.kafkaadmin.exception.RecursoProtegidoException;
import cl.duoc.talleres360.kafkaadmin.service.GrupoService;
import cl.duoc.talleres360.kafkaadmin.service.MensajeService;
import cl.duoc.talleres360.kafkaadmin.service.TopicoService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Operaciones reales del AdminClient contra un clúster embebido de 3 brokers
 * (como el de docker-compose): réplicas x3, configuración, particiones,
 * política declarada, consumer groups con lag y reset de offsets.
 */
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@EmbeddedKafka(count = 3)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdministracionKafkaIntegracionTest {

    @Autowired
    private TopicoService topicos;
    @Autowired
    private GrupoService grupos;
    @Autowired
    private MensajeService mensajes;
    @Autowired
    private EmbeddedKafkaBroker broker;

    @Test
    @Order(1)
    void alArrancarCreaLosTopicosDelSistemaConSuPolitica() {
        List<TopicoResumen> lista = topicos.listar(false);
        assertThat(lista).extracting(TopicoResumen::nombre).contains(
                "talleres360.solicitudes.eventos", "talleres360.ocupacion.talleres");
        TopicoResumen ocupacion = lista.stream().filter(t -> t.nombre().equals("talleres360.ocupacion.talleres"))
                .findFirst().orElseThrow();
        assertThat(ocupacion.particiones()).isEqualTo(3);
        assertThat(ocupacion.replicas()).isEqualTo(3);
        assertThat(ocupacion.cleanupPolicy()).isEqualTo("compact");
        assertThat(ocupacion.minInsyncReplicas()).isEqualTo("2");
        assertThat(ocupacion.protegido()).isTrue();

        Cluster cluster = topicos.cluster();
        assertThat(cluster.brokers()).hasSize(3);
        assertThat(cluster.particionesSubReplicadas()).isZero();
    }

    @Test
    @Order(2)
    void creaModificaAumentaYEliminaUnTopico() {
        topicos.crear(new CrearTopicoRequest("demo.admin", 2, (short) 3, Map.of("retention.ms", "3600000")));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            TopicoDetalle d = topicos.detalle("demo.admin");
            assertThat(d.particiones()).hasSize(2).allSatisfy(p -> {
                assertThat(p.replicas()).hasSize(3);
                assertThat(p.isr()).hasSize(3);
            });
            assertThat(d.configuracion()).anySatisfy(c -> {
                assertThat(c.clave()).isEqualTo("retention.ms");
                assertThat(c.valor()).isEqualTo("3600000");
            });
        });

        topicos.actualizarConfiguracion("demo.admin", new ActualizarConfiguracionRequest(
                Map.of("cleanup.policy", "compact"), List.of("retention.ms")));
        topicos.aumentarParticiones("demo.admin", 4);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            TopicoResumen r = topicos.listar(false).stream().filter(t -> t.nombre().equals("demo.admin")).findFirst().orElseThrow();
            assertThat(r.particiones()).isEqualTo(4);
            assertThat(r.cleanupPolicy()).isEqualTo("compact");
            assertThat(r.retentionMs()).isEqualTo("604800000"); // volvió al valor por defecto del broker
        });

        assertThatThrownBy(() -> topicos.aumentarParticiones("demo.admin", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> topicos.actualizarConfiguracion("demo.admin",
                new ActualizarConfiguracionRequest(Map.of("unclean.leader.election.enable", "true"), null)))
                .isInstanceOf(IllegalArgumentException.class);

        topicos.eliminar("demo.admin");
        assertThatThrownBy(() -> topicos.eliminar("talleres360.solicitudes.eventos"))
                .isInstanceOf(RecursoProtegidoException.class);
    }

    @Test
    @Order(3)
    void sincronizarCorrigeLaConfiguracionCambiadaAMano() {
        topicos.actualizarConfiguracion("talleres360.solicitudes.eventos",
                new ActualizarConfiguracionRequest(Map.of("retention.ms", "1000"), null));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(topicos.listar(false)).anySatisfy(t -> assertThat(t.retentionMs()).isEqualTo("1000")));

        List<ResultadoOperacion> r = topicos.sincronizar();

        assertThat(r).anySatisfy(op -> {
            assertThat(op.recurso()).isEqualTo("talleres360.solicitudes.eventos");
            assertThat(op.operacion()).isEqualTo("CORREGIDO");
            assertThat(op.detalle()).contains("retention.ms = 604800000");
        });
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(topicos.sincronizar()).allSatisfy(op -> assertThat(op.operacion()).isEqualTo("SIN_CAMBIOS")));
    }

    @Test
    @Order(4)
    void grupoConLag_yResetDeOffsets() {
        mensajes.publicar(new PublicarRequest("talleres360.solicitudes.eventos", "7", "{\"prueba\":1}", 6));

        Map<String, Object> props = KafkaTestUtils.consumerProps("grupo-prueba", "false", broker);
        props.put("auto.offset.reset", "earliest");
        try (Consumer<String, String> c = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(),
                new StringDeserializer()).createConsumer()) {
            c.subscribe(List.of("talleres360.solicitudes.eventos"));
            // Lee 2 de los 6 y confirma: quedan 4 de lag.
            int leidos = 0;
            while (leidos < 6) {
                leidos += c.poll(Duration.ofSeconds(1)).count();
            }
            var tp = new org.apache.kafka.common.TopicPartition("talleres360.solicitudes.eventos",
                    c.assignment().stream().filter(p -> c.position(p) > 0).findFirst().orElseThrow().partition());
            c.commitSync(Map.of(tp, new org.apache.kafka.clients.consumer.OffsetAndMetadata(c.position(tp) - 4)));

            GrupoDetalle activo = grupos.detalle("grupo-prueba");
            assertThat(activo.miembros()).hasSize(1);
            assertThat(activo.lagTotal()).isEqualTo(4);
            assertThatThrownBy(() -> grupos.resetearOffsets("grupo-prueba",
                    new ResetOffsetsRequest("talleres360.solicitudes.eventos", EstrategiaReset.LATEST, null)))
                    .isInstanceOf(OperacionNoPermitidaException.class);
        }

        // Grupo detenido: ahora sí se puede saltar el backlog.
        grupos.resetearOffsets("grupo-prueba",
                new ResetOffsetsRequest("talleres360.solicitudes.eventos", EstrategiaReset.LATEST, null));
        assertThat(grupos.detalle("grupo-prueba").lagTotal()).isZero();
        assertThat(grupos.listar()).anySatisfy(g -> assertThat(g.grupo()).isEqualTo("grupo-prueba"));

        List<Mensaje> ultimos = mensajes.ultimos("talleres360.solicitudes.eventos", 3);
        assertThat(ultimos).hasSize(3).allSatisfy(m -> assertThat(m.clave()).isEqualTo("7"));

        grupos.eliminar("grupo-prueba");
    }
}
