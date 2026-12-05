package cl.duoc.talleres360.kafkaadmin.service;

import cl.duoc.talleres360.kafkaadmin.config.KafkaAdminProperties;
import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.exception.KafkaNoDisponibleException;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Herramientas de operación: leer los últimos mensajes de un tópico (sin
 * consumer group, no altera offsets de nadie) y publicar mensajes de prueba,
 * por ejemplo un payload inválido para demostrar el Dead Letter Topic.
 */
@Service
public class MensajeService {

    private static final Logger log = LoggerFactory.getLogger(MensajeService.class);

    private final TopicoService topicos;
    private final ConsumerFactory<String, String> consumerFactory;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int timeout;

    public MensajeService(TopicoService topicos, ConsumerFactory<String, String> consumerFactory,
                          KafkaTemplate<String, String> kafkaTemplate, KafkaAdminProperties props) {
        this.topicos = topicos;
        this.consumerFactory = consumerFactory;
        this.kafkaTemplate = kafkaTemplate;
        this.timeout = props.timeoutSegundos();
    }

    public List<Mensaje> ultimos(String topico, int limite) {
        var descripcion = topicos.describir(List.of(topico)).get(topico);
        Map<TopicPartition, long[]> offsets = topicos.offsets(List.of(descripcion));
        List<Mensaje> mensajes = new ArrayList<>();
        // Sin group.id: "assign" manual, no hay commits ni rebalanceos.
        try (Consumer<String, String> consumidor = consumerFactory.createConsumer(null, "kafka-admin-visor")) {
            List<TopicPartition> conDatos = new ArrayList<>();
            offsets.forEach((tp, o) -> {
                if (o[1] > o[0]) {
                    conDatos.add(tp);
                }
            });
            if (conDatos.isEmpty()) {
                return List.of();
            }
            consumidor.assign(conDatos);
            conDatos.forEach(tp -> consumidor.seek(tp, Math.max(offsets.get(tp)[0], offsets.get(tp)[1] - limite)));
            long limiteTiempo = System.currentTimeMillis() + timeout * 1000L;
            Set<TopicPartition> pendientes = new HashSet<>(conDatos);
            while (!pendientes.isEmpty() && System.currentTimeMillis() < limiteTiempo) {
                for (ConsumerRecord<String, String> r : consumidor.poll(Duration.ofMillis(500))) {
                    mensajes.add(new Mensaje(r.partition(), r.offset(), Instant.ofEpochMilli(r.timestamp()), r.key(),
                            r.value(), headers(r)));
                }
                pendientes.removeIf(tp -> consumidor.position(tp) >= offsets.get(tp)[1]);
            }
        }
        return mensajes.stream()
                .sorted(Comparator.comparing(Mensaje::timestamp).reversed().thenComparing(Mensaje::offset, Comparator.reverseOrder()))
                .limit(limite)
                .toList();
    }

    public List<Publicacion> publicar(PublicarRequest req) {
        topicos.describir(List.of(req.topico())); // 404 si no existe
        int cantidad = req.cantidad() == null ? 1 : req.cantidad();
        List<Publicacion> resultado = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            try {
                var meta = kafkaTemplate.send(req.topico(), req.clave(), req.valor())
                        .get(timeout, TimeUnit.SECONDS).getRecordMetadata();
                resultado.add(new Publicacion(meta.topic(), meta.partition(), meta.offset(), req.clave()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new KafkaNoDisponibleException("Interrumpido publicando", e);
            } catch (ExecutionException | TimeoutException e) {
                throw new KafkaNoDisponibleException("Kafka no confirmó la publicación en " + req.topico(), e);
            }
        }
        log.info("[KAFKA-ADMIN] {} mensaje(s) de prueba publicados en {} (clave={})", cantidad, req.topico(), req.clave());
        return resultado;
    }

    private static Map<String, String> headers(ConsumerRecord<?, ?> r) {
        Map<String, String> h = new LinkedHashMap<>();
        for (Header header : r.headers()) {
            String nombre = header.key();
            byte[] v = header.value();
            if (v == null) {
                h.put(nombre, null);
            } else if (nombre.endsWith("-offset") && v.length == 8) {
                h.put(nombre, String.valueOf(java.nio.ByteBuffer.wrap(v).getLong()));
            } else if ((nombre.endsWith("-partition") || nombre.endsWith("-timestamp")) && (v.length == 4 || v.length == 8)) {
                h.put(nombre, String.valueOf(v.length == 4 ? java.nio.ByteBuffer.wrap(v).getInt() : java.nio.ByteBuffer.wrap(v).getLong()));
            } else {
                h.put(nombre, new String(v, StandardCharsets.UTF_8));
            }
        }
        return h;
    }
}
