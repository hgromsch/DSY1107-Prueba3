package cl.duoc.talleres360.kafkaadmin.service;

import cl.duoc.talleres360.kafkaadmin.config.KafkaAdminProperties;
import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.exception.RecursoNoEncontradoException;
import cl.duoc.talleres360.kafkaadmin.exception.RecursoProtegidoException;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.TopicPartitionInfo;
import org.apache.kafka.common.config.ConfigResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cl.duoc.talleres360.kafkaadmin.service.AdminKafka.esperar;

/**
 * Gestión de tópicos y del clúster con el AdminClient: crear, listar,
 * describir, modificar configuración, aumentar particiones, eliminar y
 * sincronizar con la política declarada.
 */
@Service
public class TopicoService {

    private static final Logger log = LoggerFactory.getLogger(TopicoService.class);

    private final AdminClient admin;
    private final KafkaAdminProperties props;
    private final int timeout;

    public TopicoService(AdminClient admin, KafkaAdminProperties props) {
        this.admin = admin;
        this.props = props;
        this.timeout = props.timeoutSegundos();
    }

    // ------------------------------------------------------------ clúster
    public Cluster cluster() {
        DescribeClusterResult c = admin.describeCluster();
        String clusterId = esperar(c.clusterId(), timeout, "describir clúster");
        Node controlador = esperar(c.controller(), timeout, "describir clúster");
        Collection<Node> nodos = esperar(c.nodes(), timeout, "describir clúster");

        Map<String, TopicDescription> topicos = describir(nombres(false));
        Map<Integer, Integer> lideres = new HashMap<>();
        Map<Integer, Integer> replicas = new HashMap<>();
        int particiones = 0;
        int subReplicadas = 0;
        int sinLider = 0;
        for (TopicDescription t : topicos.values()) {
            for (TopicPartitionInfo p : t.partitions()) {
                particiones++;
                if (p.leader() == null || p.leader().isEmpty()) {
                    sinLider++;
                } else {
                    lideres.merge(p.leader().id(), 1, Integer::sum);
                }
                p.replicas().forEach(r -> replicas.merge(r.id(), 1, Integer::sum));
                if (p.isr().size() < p.replicas().size()) {
                    subReplicadas++;
                }
            }
        }
        List<Broker> brokers = nodos.stream()
                .sorted(Comparator.comparingInt(Node::id))
                .map(n -> new Broker(n.id(), n.host(), n.port(), n.rack(), n.id() == controlador.id(),
                        lideres.getOrDefault(n.id(), 0), replicas.getOrDefault(n.id(), 0)))
                .toList();
        return new Cluster(clusterId, controlador.id(), brokers, topicos.size(), particiones, subReplicadas, sinLider);
    }

    // ------------------------------------------------------------ lectura
    public List<TopicoResumen> listar(boolean incluirInternos) {
        Map<String, TopicDescription> descripciones = describir(nombres(incluirInternos));
        if (descripciones.isEmpty()) {
            return List.of();
        }
        Map<String, Config> configs = configuraciones(descripciones.keySet());
        Map<TopicPartition, long[]> offsets = offsets(descripciones.values());

        return descripciones.values().stream()
                .sorted(Comparator.comparing(TopicDescription::name))
                .map(t -> {
                    Config c = configs.get(t.name());
                    long mensajes = t.partitions().stream()
                            .mapToLong(p -> {
                                long[] o = offsets.get(new TopicPartition(t.name(), p.partition()));
                                return o == null ? 0 : o[1] - o[0];
                            }).sum();
                    int subReplicadas = (int) t.partitions().stream()
                            .filter(p -> p.isr().size() < p.replicas().size()).count();
                    return new TopicoResumen(t.name(), t.partitions().size(), t.partitions().get(0).replicas().size(),
                            valor(c, "cleanup.policy"), valor(c, "retention.ms"), valor(c, "min.insync.replicas"),
                            mensajes, subReplicadas, props.esProtegido(t.name()));
                })
                .toList();
    }

    public TopicoDetalle detalle(String nombre) {
        TopicDescription t = describir(List.of(nombre)).get(nombre);
        Config c = configuraciones(List.of(nombre)).get(nombre);
        Map<TopicPartition, long[]> offsets = offsets(List.of(t));
        List<Particion> particiones = t.partitions().stream()
                .map(p -> {
                    long[] o = offsets.getOrDefault(new TopicPartition(nombre, p.partition()), new long[]{0, 0});
                    return new Particion(p.partition(),
                            p.leader() == null || p.leader().isEmpty() ? null : p.leader().id(),
                            p.replicas().stream().map(Node::id).toList(),
                            p.isr().stream().map(Node::id).toList(),
                            o[0], o[1], p.isr().size() < p.replicas().size());
                })
                .toList();
        // Se muestran las claves cambiadas respecto del broker + las que la API permite editar.
        List<Configuracion> configuracion = c.entries().stream()
                .filter(e -> e.source() == ConfigEntry.ConfigSource.DYNAMIC_TOPIC_CONFIG
                        || props.clavesEditables().contains(e.name()))
                .sorted(Comparator.comparing(ConfigEntry::name))
                .map(e -> new Configuracion(e.name(), e.value(), e.source().name(),
                        props.clavesEditables().contains(e.name())))
                .toList();
        return new TopicoDetalle(nombre, t.isInternal(), props.esProtegido(nombre),
                t.partitions().get(0).replicas().size(), particiones, configuracion);
    }

    // ------------------------------------------------------------ escritura
    public ResultadoOperacion crear(CrearTopicoRequest req) {
        Map<String, String> config = req.configuracion() == null ? Map.of() : req.configuracion();
        validarClaves(config.keySet());
        NewTopic nuevo = new NewTopic(req.nombre(), req.particiones(), req.replicas()).configs(config);
        esperar(admin.createTopics(List.of(nuevo)).all(), timeout, "crear tópico " + req.nombre());
        esperarMetadatos(req.nombre(), req.particiones());
        log.info("[KAFKA-ADMIN] tópico creado {} ({} particiones x {} réplicas) config={}",
                req.nombre(), req.particiones(), req.replicas(), config);
        return new ResultadoOperacion("CREAR_TOPICO", req.nombre(), List.of(
                req.particiones() + " particiones", req.replicas() + " réplicas", "configuración: " + config));
    }

    public ResultadoOperacion actualizarConfiguracion(String nombre, ActualizarConfiguracionRequest req) {
        Map<String, String> establecer = req.establecer() == null ? Map.of() : req.establecer();
        List<String> restablecer = req.restablecer() == null ? List.of() : req.restablecer();
        if (establecer.isEmpty() && restablecer.isEmpty()) {
            throw new IllegalArgumentException("Indica al menos una clave en 'establecer' o 'restablecer'");
        }
        validarClaves(establecer.keySet());
        validarClaves(restablecer);
        describir(List.of(nombre)); // 404 si no existe

        List<AlterConfigOp> ops = new ArrayList<>();
        establecer.forEach((k, v) -> ops.add(new AlterConfigOp(new ConfigEntry(k, v), AlterConfigOp.OpType.SET)));
        restablecer.forEach(k -> ops.add(new AlterConfigOp(new ConfigEntry(k, null), AlterConfigOp.OpType.DELETE)));
        ConfigResource recurso = new ConfigResource(ConfigResource.Type.TOPIC, nombre);
        esperar(admin.incrementalAlterConfigs(Map.of(recurso, ops)).all(), timeout, "modificar configuración de " + nombre);

        List<String> detalle = new ArrayList<>();
        establecer.forEach((k, v) -> detalle.add(k + " = " + v));
        restablecer.forEach(k -> detalle.add(k + " -> valor por defecto"));
        log.info("[KAFKA-ADMIN] configuración de {} modificada: {}", nombre, detalle);
        return new ResultadoOperacion("MODIFICAR_CONFIGURACION", nombre, detalle);
    }

    public ResultadoOperacion aumentarParticiones(String nombre, int total) {
        int actuales = describir(List.of(nombre)).get(nombre).partitions().size();
        if (total <= actuales) {
            throw new IllegalArgumentException("El tópico ya tiene " + actuales
                    + " particiones: Kafka solo permite AUMENTARLAS (reducir rompería el orden por clave)");
        }
        esperar(admin.createPartitions(Map.of(nombre, NewPartitions.increaseTo(total))).all(), timeout,
                "aumentar particiones de " + nombre);
        esperarMetadatos(nombre, total);
        log.info("[KAFKA-ADMIN] {}: particiones {} -> {}", nombre, actuales, total);
        return new ResultadoOperacion("AUMENTAR_PARTICIONES", nombre, List.of(actuales + " -> " + total,
                "Ojo: las claves existentes pueden cambiar de partición para los mensajes nuevos"));
    }

    public ResultadoOperacion eliminar(String nombre) {
        if (props.esProtegido(nombre)) {
            throw new RecursoProtegidoException(nombre);
        }
        describir(List.of(nombre));
        esperar(admin.deleteTopics(List.of(nombre)).all(), timeout, "eliminar tópico " + nombre);
        log.info("[KAFKA-ADMIN] tópico eliminado {}", nombre);
        return new ResultadoOperacion("ELIMINAR_TOPICO", nombre, List.of("eliminado"));
    }

    /**
     * Lleva el clúster a la política declarada (application.yml): crea los
     * tópicos que falten, aumenta particiones y aplica la configuración.
     * Idempotente: correrlo dos veces no cambia nada la segunda vez.
     */
    public List<ResultadoOperacion> sincronizar() {
        Set<String> existentes = nombres(false);
        List<ResultadoOperacion> resultado = new ArrayList<>();
        for (var declarado : props.topicos()) {
            Map<String, String> config = declarado.configuracion() == null ? Map.of() : declarado.configuracion();
            if (!existentes.contains(declarado.nombre())) {
                resultado.add(crear(new CrearTopicoRequest(declarado.nombre(), declarado.particiones(),
                        declarado.replicas(), config)));
                continue;
            }
            List<String> cambios = new ArrayList<>();
            int actuales = describir(List.of(declarado.nombre())).get(declarado.nombre()).partitions().size();
            if (actuales < declarado.particiones()) {
                aumentarParticiones(declarado.nombre(), declarado.particiones());
                cambios.add("particiones " + actuales + " -> " + declarado.particiones());
            }
            Config actual = configuraciones(List.of(declarado.nombre())).get(declarado.nombre());
            Map<String, String> distintas = config.entrySet().stream()
                    .filter(e -> !e.getValue().equals(valor(actual, e.getKey())))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            if (!distintas.isEmpty()) {
                List<AlterConfigOp> ops = distintas.entrySet().stream()
                        .map(e -> new AlterConfigOp(new ConfigEntry(e.getKey(), e.getValue()), AlterConfigOp.OpType.SET))
                        .toList();
                esperar(admin.incrementalAlterConfigs(Map.of(
                                new ConfigResource(ConfigResource.Type.TOPIC, declarado.nombre()), ops)).all(),
                        timeout, "sincronizar " + declarado.nombre());
                distintas.forEach((k, v) -> cambios.add(k + " = " + v));
            }
            resultado.add(new ResultadoOperacion(cambios.isEmpty() ? "SIN_CAMBIOS" : "CORREGIDO",
                    declarado.nombre(), cambios));
        }
        return resultado;
    }

    // ------------------------------------------------------------ apoyo
    /**
     * El controlador confirma la operación antes de que TODOS los brokers
     * actualicen sus metadatos: se espera (máx. timeout) a que el tópico se vea
     * con sus particiones, así la respuesta y la siguiente lectura son coherentes.
     */
    private void esperarMetadatos(String nombre, int particiones) {
        long limite = System.currentTimeMillis() + timeout * 1000L;
        while (System.currentTimeMillis() < limite) {
            try {
                if (describir(List.of(nombre)).get(nombre).partitions().size() >= particiones) {
                    return;
                }
            } catch (RecursoNoEncontradoException e) {
                // todavía no se propaga
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.warn("[KAFKA-ADMIN] {} aún no se ve en todos los brokers tras {} s", nombre, timeout);
    }

    Set<String> nombres(boolean incluirInternos) {
        return esperar(admin.listTopics(new ListTopicsOptions().listInternal(incluirInternos)).names(),
                timeout, "listar tópicos");
    }

    Map<String, TopicDescription> describir(Collection<String> nombres) {
        if (nombres.isEmpty()) {
            return Map.of();
        }
        try {
            return esperar(admin.describeTopics(nombres).allTopicNames(), timeout, "describir tópicos");
        } catch (org.apache.kafka.common.errors.UnknownTopicOrPartitionException e) {
            throw new RecursoNoEncontradoException("No existe el tópico " + String.join(", ", nombres));
        }
    }

    private Map<String, Config> configuraciones(Collection<String> nombres) {
        List<ConfigResource> recursos = nombres.stream()
                .map(n -> new ConfigResource(ConfigResource.Type.TOPIC, n)).toList();
        return esperar(admin.describeConfigs(recursos).all(), timeout, "leer configuración").entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().name(), Map.Entry::getValue));
    }

    /** offset inicial y final de cada partición: [inicio, fin]. */
    Map<TopicPartition, long[]> offsets(Collection<TopicDescription> topicos) {
        List<TopicPartition> tps = topicos.stream()
                .flatMap(t -> t.partitions().stream().map(p -> new TopicPartition(t.name(), p.partition())))
                .toList();
        if (tps.isEmpty()) {
            return Map.of();
        }
        var inicio = esperar(admin.listOffsets(tps.stream()
                .collect(Collectors.toMap(Function.identity(), tp -> OffsetSpec.earliest()))).all(), timeout, "offsets");
        var fin = esperar(admin.listOffsets(tps.stream()
                .collect(Collectors.toMap(Function.identity(), tp -> OffsetSpec.latest()))).all(), timeout, "offsets");
        Map<TopicPartition, long[]> r = new HashMap<>();
        tps.forEach(tp -> r.put(tp, new long[]{inicio.get(tp).offset(), fin.get(tp).offset()}));
        return r;
    }

    private void validarClaves(Collection<String> claves) {
        List<String> noPermitidas = claves.stream().filter(k -> !props.clavesEditables().contains(k)).sorted().toList();
        if (!noPermitidas.isEmpty()) {
            throw new IllegalArgumentException("Configuración no permitida: " + noPermitidas
                    + ". Permitidas: " + new TreeSet<>(props.clavesEditables()));
        }
    }

    private static String valor(Config c, String clave) {
        if (c == null) {
            return null;
        }
        ConfigEntry e = c.get(clave);
        return e == null ? null : e.value();
    }
}
