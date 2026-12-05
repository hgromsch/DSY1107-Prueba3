package cl.duoc.talleres360.kafkaadmin.service;

import cl.duoc.talleres360.kafkaadmin.config.KafkaAdminProperties;
import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.exception.OperacionNoPermitidaException;
import cl.duoc.talleres360.kafkaadmin.exception.RecursoNoEncontradoException;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.ConsumerGroupState;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cl.duoc.talleres360.kafkaadmin.service.AdminKafka.esperar;

/**
 * Supervisión y mantenimiento de consumer groups: estado, miembros, qué
 * partición tiene cada consumidor, offsets confirmados y LAG (mensajes que
 * el grupo todavía no procesa = fin de la partición - offset confirmado).
 */
@Service
public class GrupoService {

    private static final Logger log = LoggerFactory.getLogger(GrupoService.class);

    private final AdminClient admin;
    private final int timeout;

    public GrupoService(AdminClient admin, KafkaAdminProperties props) {
        this.admin = admin;
        this.timeout = props.timeoutSegundos();
    }

    @SuppressWarnings("deprecation") // ConsumerGroupListing.state(): vigente en kafka-clients 3.x
    public List<GrupoResumen> listar() {
        Collection<ConsumerGroupListing> grupos = esperar(admin.listConsumerGroups().all(), timeout, "listar grupos");
        if (grupos.isEmpty()) {
            return List.of();
        }
        List<String> ids = grupos.stream().map(ConsumerGroupListing::groupId).sorted().toList();
        Map<String, ConsumerGroupDescription> descripciones =
                esperar(admin.describeConsumerGroups(ids).all(), timeout, "describir grupos");
        return ids.stream().map(id -> {
            ConsumerGroupDescription d = descripciones.get(id);
            Map<TopicPartition, OffsetAndMetadata> confirmados = confirmados(id);
            Map<TopicPartition, Long> fin = finDe(confirmados.keySet());
            long lag = confirmados.entrySet().stream()
                    .mapToLong(e -> lag(fin.get(e.getKey()), e.getValue())).sum();
            List<String> topicos = confirmados.keySet().stream().map(TopicPartition::topic).distinct().sorted().toList();
            return new GrupoResumen(id, d.state().name(), d.members().size(),
                    d.coordinator() == null ? null : d.coordinator().id(), topicos, lag);
        }).toList();
    }

    public GrupoDetalle detalle(String grupo) {
        ConsumerGroupDescription d = describir(grupo);
        Map<TopicPartition, String> dueño = new HashMap<>();
        List<Miembro> miembros = d.members().stream().map(m -> {
            m.assignment().topicPartitions().forEach(tp -> dueño.put(tp, m.clientId()));
            return new Miembro(m.consumerId(), m.clientId(), m.host(),
                    m.assignment().topicPartitions().stream()
                            .sorted(Comparator.comparing(TopicPartition::topic).thenComparingInt(TopicPartition::partition))
                            .map(tp -> tp.topic() + "-" + tp.partition()).toList());
        }).toList();

        Map<TopicPartition, OffsetAndMetadata> confirmados = confirmados(grupo);
        Set<TopicPartition> particiones = new HashSet<>(confirmados.keySet());
        particiones.addAll(dueño.keySet());
        Map<TopicPartition, Long> fin = finDe(particiones);
        List<OffsetParticion> offsets = particiones.stream()
                .sorted(Comparator.comparing(TopicPartition::topic).thenComparingInt(TopicPartition::partition))
                .map(tp -> {
                    OffsetAndMetadata c = confirmados.get(tp);
                    long finP = fin.getOrDefault(tp, 0L);
                    return new OffsetParticion(tp.topic(), tp.partition(), c == null ? null : c.offset(), finP,
                            lag(finP, c), dueño.get(tp));
                }).toList();
        return new GrupoDetalle(grupo, d.state().name(), d.partitionAssignor(),
                d.coordinator() == null ? null : d.coordinator().id(), miembros, offsets,
                offsets.stream().mapToLong(OffsetParticion::lag).sum());
    }

    /**
     * Mueve los offsets del grupo en un tópico (replay o saltarse el backlog).
     * Kafka exige que el grupo no tenga consumidores activos: si los tiene,
     * responde 409 en vez de dejar al grupo en un estado inconsistente.
     */
    public ResultadoOperacion resetearOffsets(String grupo, ResetOffsetsRequest req) {
        ConsumerGroupDescription d = describir(grupo);
        if (d.state() != ConsumerGroupState.EMPTY && d.state() != ConsumerGroupState.DEAD) {
            throw new OperacionNoPermitidaException("El grupo " + grupo + " está " + d.state()
                    + " con " + d.members().size() + " consumidores: detenlos antes de mover sus offsets");
        }
        TopicDescription t = esperar(admin.describeTopics(List.of(req.topico())).allTopicNames(), timeout,
                "describir " + req.topico()).get(req.topico());
        OffsetSpec spec = switch (req.estrategia()) {
            case EARLIEST -> OffsetSpec.earliest();
            case LATEST -> OffsetSpec.latest();
            case TIMESTAMP -> {
                if (req.timestamp() == null) {
                    throw new IllegalArgumentException("La estrategia TIMESTAMP requiere 'timestamp'");
                }
                yield OffsetSpec.forTimestamp(req.timestamp().toEpochMilli());
            }
        };
        Map<TopicPartition, OffsetSpec> pedido = t.partitions().stream()
                .collect(Collectors.toMap(p -> new TopicPartition(req.topico(), p.partition()), p -> spec));
        var destino = esperar(admin.listOffsets(pedido).all(), timeout, "calcular offsets");
        Map<TopicPartition, Long> fin = finDe(pedido.keySet());
        Map<TopicPartition, OffsetAndMetadata> nuevos = new HashMap<>();
        destino.forEach((tp, info) ->
                // Con TIMESTAMP posterior al último mensaje Kafka responde -1: se usa el final.
                nuevos.put(tp, new OffsetAndMetadata(info.offset() < 0 ? fin.get(tp) : info.offset())));
        esperar(admin.alterConsumerGroupOffsets(grupo, nuevos).all(), timeout, "mover offsets de " + grupo);

        List<String> detalle = nuevos.entrySet().stream()
                .sorted(Comparator.comparingInt(e -> e.getKey().partition()))
                .map(e -> e.getKey() + " -> " + e.getValue().offset()).toList();
        log.info("[KAFKA-ADMIN] offsets de {} en {} movidos a {}: {}", grupo, req.topico(), req.estrategia(), detalle);
        return new ResultadoOperacion("RESET_OFFSETS_" + req.estrategia(), grupo, detalle);
    }

    public ResultadoOperacion eliminar(String grupo) {
        ConsumerGroupDescription d = describir(grupo);
        if (!d.members().isEmpty()) {
            throw new OperacionNoPermitidaException("El grupo " + grupo + " tiene consumidores activos");
        }
        esperar(admin.deleteConsumerGroups(List.of(grupo)).all(), timeout, "eliminar grupo " + grupo);
        log.info("[KAFKA-ADMIN] grupo eliminado {}", grupo);
        return new ResultadoOperacion("ELIMINAR_GRUPO", grupo, List.of("offsets confirmados eliminados"));
    }

    private ConsumerGroupDescription describir(String grupo) {
        ConsumerGroupDescription d = esperar(admin.describeConsumerGroups(List.of(grupo)).all(), timeout,
                "describir grupo " + grupo).get(grupo);
        if (d == null || d.state() == ConsumerGroupState.DEAD && d.members().isEmpty() && confirmados(grupo).isEmpty()) {
            throw new RecursoNoEncontradoException("No existe el consumer group " + grupo);
        }
        return d;
    }

    private Map<TopicPartition, OffsetAndMetadata> confirmados(String grupo) {
        Map<TopicPartition, OffsetAndMetadata> m = esperar(
                admin.listConsumerGroupOffsets(grupo).partitionsToOffsetAndMetadata(), timeout, "offsets de " + grupo);
        Map<TopicPartition, OffsetAndMetadata> r = new HashMap<>();
        m.forEach((tp, o) -> {
            if (o != null) {
                r.put(tp, o);
            }
        });
        return r;
    }

    private Map<TopicPartition, Long> finDe(Collection<TopicPartition> tps) {
        if (tps.isEmpty()) {
            return Map.of();
        }
        var fin = esperar(admin.listOffsets(tps.stream()
                .collect(Collectors.toMap(Function.identity(), tp -> OffsetSpec.latest()))).all(), timeout, "offsets finales");
        Map<TopicPartition, Long> r = new HashMap<>();
        fin.forEach((tp, info) -> r.put(tp, info.offset()));
        return r;
    }

    private static long lag(Long fin, OffsetAndMetadata confirmado) {
        if (fin == null) {
            return 0;
        }
        return Math.max(0, fin - (confirmado == null ? 0 : confirmado.offset()));
    }
}
