package cl.duoc.talleres360.admin.service;

import cl.duoc.talleres360.admin.cliente.RabbitManagementClient;
import cl.duoc.talleres360.admin.config.MensajeriaProperties;
import cl.duoc.talleres360.admin.dto.*;
import cl.duoc.talleres360.admin.exception.RecursoDuplicadoException;
import cl.duoc.talleres360.admin.exception.RecursoNoEncontradoException;
import cl.duoc.talleres360.admin.exception.RecursoProtegidoException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Binding.DestinationType;
import org.springframework.amqp.core.CustomExchange;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Toda la administración de RabbitMQ del sistema vive aquí (guía 2.3.1,
 * "RabbitResourceManager"). Los controladores solo llaman a estos métodos de
 * alto nivel y no conocen RabbitAdmin, canales AMQP ni la API de management.
 */
@Service
public class RabbitAdminService {

    private static final Logger log = LoggerFactory.getLogger(RabbitAdminService.class);
    private static final String SUFIJO_DLQ = ".dlq";

    private final RabbitAdmin rabbitAdmin;
    private final RabbitTemplate rabbitTemplate;
    private final RabbitManagementClient management;
    private final MensajeriaProperties props;
    private final ObjectMapper objectMapper;

    public RabbitAdminService(RabbitAdmin rabbitAdmin, RabbitTemplate rabbitTemplate,
                              RabbitManagementClient management, MensajeriaProperties props,
                              ObjectMapper objectMapper) {
        this.rabbitAdmin = rabbitAdmin;
        this.rabbitTemplate = rabbitTemplate;
        this.management = management;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    // ============================== Colas ==============================

    public List<ColaInfo> listarColas() {
        return management.colas().stream().map(this::aColaInfo).toList();
    }

    public ColaInfo obtenerCola(String nombre) {
        return management.colas().stream()
                .filter(c -> nombre.equals(c.path("name").asText()))
                .findFirst()
                .map(this::aColaInfo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la cola '" + nombre + "'"));
    }

    /**
     * Crea la cola y, si se pide, su DLQ "&lt;nombre&gt;.dlq" enlazada al DLX con
     * routing key = nombre de la cola. Es el mismo patrón que usan las colas
     * de Talleres360 declaradas en RabbitMQConfig.
     */
    public ResultadoOperacion crearCola(CrearColaRequest req) {
        if (existeCola(req.nombre())) {
            throw new RecursoDuplicadoException("La cola '" + req.nombre() + "' ya existe");
        }
        List<String> creados = new ArrayList<>();
        QueueBuilder builder = req.esDurable() ? QueueBuilder.durable(req.nombre()) : QueueBuilder.nonDurable(req.nombre());
        if (req.tipo() == TipoCola.QUORUM) {
            builder.quorum();
            if (req.maxEntregas() != null) {
                builder.deliveryLimit(req.maxEntregas());
            }
        }
        if (req.ttlMs() != null) {
            builder.ttl(req.ttlMs().intValue());
        }
        if (req.maxLength() != null) {
            builder.maxLength(req.maxLength());
        }
        if (req.conDlq()) {
            String dlx = req.deadLetterExchange();
            if (!management.existeExchange(dlx)) {
                throw new RecursoNoEncontradoException("No existe el dead-letter exchange '" + dlx + "'");
            }
            String nombreDlq = req.nombre() + SUFIJO_DLQ;
            Queue dlq = req.tipo() == TipoCola.QUORUM
                    ? QueueBuilder.durable(nombreDlq).quorum().build()
                    : QueueBuilder.durable(nombreDlq).build();
            rabbitAdmin.declareQueue(dlq);
            rabbitAdmin.declareBinding(new Binding(nombreDlq, DestinationType.QUEUE, dlx, req.nombre(), null));
            builder.deadLetterExchange(dlx).deadLetterRoutingKey(req.nombre());
            creados.add(nombreDlq);
        }
        rabbitAdmin.declareQueue(builder.build());
        creados.add(0, req.nombre());
        log.info("[ADMIN] Cola creada: {} (tipo={}, dlq={})", req.nombre(), req.tipo(), req.conDlq());
        return new ResultadoOperacion("COLA_CREADA", creados,
                req.conDlq() ? "Cola y DLQ creadas; la DLQ recibe lo rechazado vía " + req.deadLetterExchange() : "Cola creada");
    }

    public ResultadoOperacion eliminarCola(String nombre, boolean soloSiVacia) {
        verificarNoProtegido(nombre);
        if (!existeCola(nombre)) {
            throw new RecursoNoEncontradoException("No existe la cola '" + nombre + "'");
        }
        // unused=false, empty=soloSiVacia: si se pide y tiene mensajes, el broker responde 406.
        rabbitAdmin.deleteQueue(nombre, false, soloSiVacia);
        log.info("[ADMIN] Cola eliminada: {}", nombre);
        return ResultadoOperacion.de("COLA_ELIMINADA", "Cola eliminada", nombre);
    }

    public ResultadoOperacion purgarCola(String nombre) {
        if (!existeCola(nombre)) {
            throw new RecursoNoEncontradoException("No existe la cola '" + nombre + "'");
        }
        int eliminados = rabbitAdmin.purgeQueue(nombre);
        log.info("[ADMIN] Cola purgada: {} ({} mensajes)", nombre, eliminados);
        return ResultadoOperacion.de("COLA_PURGADA", eliminados + " mensajes eliminados", nombre);
    }

    /**
     * Devuelve los mensajes de una DLQ a su exchange y routing key de origen,
     * leídos del header x-death que agrega RabbitMQ al hacer dead-lettering.
     * Cada mensaje se confirma (ack) en la DLQ solo después de republicarlo.
     */
    public ResultadoOperacion reprocesarDlq(String nombreDlq) {
        if (!nombreDlq.endsWith(SUFIJO_DLQ)) {
            throw new IllegalArgumentException("Solo se pueden reprocesar colas DLQ (terminadas en .dlq)");
        }
        if (!existeCola(nombreDlq)) {
            throw new RecursoNoEncontradoException("No existe la cola '" + nombreDlq + "'");
        }
        int[] resultado = rabbitTemplate.execute(canal -> {
            int pendientes = Math.min(canal.queueDeclarePassive(nombreDlq).getMessageCount(),
                    props.politica().maxMensajesReproceso());
            int movidos = 0;
            int omitidos = 0;
            for (int i = 0; i < pendientes; i++) {
                GetResponse r = canal.basicGet(nombreDlq, false);
                if (r == null) {
                    break;
                }
                long tag = r.getEnvelope().getDeliveryTag();
                String[] origen = origenDeadLetter(r.getProps());
                if (origen == null) {
                    canal.basicNack(tag, false, true);
                    omitidos++;
                    continue;
                }
                canal.basicPublish(origen[0], origen[1], r.getProps(), r.getBody());
                canal.basicAck(tag, false);
                movidos++;
            }
            return new int[]{movidos, omitidos};
        });
        log.info("[ADMIN] Reproceso de {}: {} reenviados, {} sin origen", nombreDlq, resultado[0], resultado[1]);
        return ResultadoOperacion.de("DLQ_REPROCESADA",
                resultado[0] + " mensajes devueltos a su cola de origen, " + resultado[1] + " sin x-death (se quedan)",
                nombreDlq);
    }

    // ============================== Exchanges ==============================

    public List<ExchangeInfo> listarExchanges() {
        return management.exchanges().stream()
                .filter(e -> !e.path("name").asText().isEmpty())   // el default exchange "" no se administra
                .map(e -> new ExchangeInfo(e.path("name").asText(), e.path("type").asText(),
                        e.path("durable").asBoolean(), e.path("internal").asBoolean(),
                        props.esProtegido(e.path("name").asText())))
                .toList();
    }

    public ResultadoOperacion crearExchange(CrearExchangeRequest req) {
        if (management.existeExchange(req.nombre())) {
            throw new RecursoDuplicadoException("El exchange '" + req.nombre() + "' ya existe");
        }
        Exchange exchange = new CustomExchange(req.nombre(), req.tipo().name().toLowerCase(), req.esDurable(), false);
        rabbitAdmin.declareExchange(exchange);
        log.info("[ADMIN] Exchange creado: {} ({})", req.nombre(), req.tipo());
        return ResultadoOperacion.de("EXCHANGE_CREADO", "Exchange " + req.tipo() + " creado", req.nombre());
    }

    public ResultadoOperacion eliminarExchange(String nombre) {
        verificarNoProtegido(nombre);
        if (!management.existeExchange(nombre)) {
            throw new RecursoNoEncontradoException("No existe el exchange '" + nombre + "'");
        }
        rabbitAdmin.deleteExchange(nombre);
        log.info("[ADMIN] Exchange eliminado: {}", nombre);
        return ResultadoOperacion.de("EXCHANGE_ELIMINADO", "Exchange eliminado", nombre);
    }

    // ============================== Bindings ==============================

    public List<BindingInfo> listarBindings() {
        return management.bindings().stream()
                .filter(b -> !b.path("source").asText().isEmpty())  // bindings implícitos al default exchange
                .map(b -> new BindingInfo(b.path("source").asText(), b.path("destination").asText(),
                        b.path("destination_type").asText(), b.path("routing_key").asText()))
                .toList();
    }

    public ResultadoOperacion crearBinding(BindingRequest req) {
        verificarExchangeYCola(req);
        rabbitAdmin.declareBinding(aBinding(req));
        log.info("[ADMIN] Binding creado: {} --[{}]--> {}", req.exchange(), req.routingKey(), req.cola());
        return ResultadoOperacion.de("BINDING_CREADO",
                req.exchange() + " --[" + req.routingKey() + "]--> " + req.cola(), req.exchange(), req.cola());
    }

    public ResultadoOperacion eliminarBinding(BindingRequest req) {
        if (props.esProtegido(req.exchange()) && props.esProtegido(req.cola())) {
            throw new RecursoProtegidoException(req.exchange() + " -> " + req.cola());
        }
        verificarExchangeYCola(req);
        rabbitAdmin.removeBinding(aBinding(req));
        log.info("[ADMIN] Binding eliminado: {} --[{}]--> {}", req.exchange(), req.routingKey(), req.cola());
        return ResultadoOperacion.de("BINDING_ELIMINADO",
                req.exchange() + " --[" + req.routingKey() + "]--> " + req.cola(), req.exchange(), req.cola());
    }

    // ============================== Clúster ==============================

    public ClusterInfo cluster() {
        JsonNode overview = management.overview();
        List<NodoInfo> nodos = management.nodos().stream()
                .map(n -> new NodoInfo(n.path("name").asText(), n.path("running").asBoolean(),
                        n.path("type").asText(), n.path("uptime").asLong(), n.path("mem_used").asLong()))
                .toList();
        return new ClusterInfo(overview.path("cluster_name").asText(), overview.path("rabbitmq_version").asText(), nodos);
    }

    // ============================== Auxiliares ==============================

    private boolean existeCola(String nombre) {
        return rabbitAdmin.getQueueProperties(nombre) != null;
    }

    private void verificarNoProtegido(String nombre) {
        if (props.esProtegido(nombre)) {
            throw new RecursoProtegidoException(nombre);
        }
    }

    private void verificarExchangeYCola(BindingRequest req) {
        if (!management.existeExchange(req.exchange())) {
            throw new RecursoNoEncontradoException("No existe el exchange '" + req.exchange() + "'");
        }
        if (!existeCola(req.cola())) {
            throw new RecursoNoEncontradoException("No existe la cola '" + req.cola() + "'");
        }
    }

    private static Binding aBinding(BindingRequest req) {
        return new Binding(req.cola(), DestinationType.QUEUE, req.exchange(), req.routingKey(), null);
    }

    @SuppressWarnings("unchecked")
    private ColaInfo aColaInfo(JsonNode c) {
        String nombre = c.path("name").asText();
        List<String> miembros = new ArrayList<>();
        c.path("members").forEach(m -> miembros.add(m.asText()));
        String lider = c.hasNonNull("leader") ? c.path("leader").asText() : c.path("node").asText();
        Map<String, Object> argumentos = objectMapper.convertValue(c.path("arguments"), Map.class);
        return new ColaInfo(nombre, c.path("type").asText(), c.path("durable").asBoolean(),
                c.path("messages").asLong(), c.path("messages_ready").asLong(),
                c.path("messages_unacknowledged").asLong(), c.path("consumers").asInt(),
                lider, miembros, argumentos, props.esProtegido(nombre));
    }

    /** Lee exchange y routing key originales del primer registro de x-death. */
    @SuppressWarnings("unchecked")
    private static String[] origenDeadLetter(AMQP.BasicProperties propiedades) {
        Map<String, Object> headers = propiedades.getHeaders();
        if (headers == null || !(headers.get("x-death") instanceof List<?> muertes) || muertes.isEmpty()) {
            return null;
        }
        Map<String, Object> primera = (Map<String, Object>) muertes.get(0);
        Object exchange = primera.get("exchange");
        Object routingKeys = primera.get("routing-keys");
        if (exchange == null || !(routingKeys instanceof List<?> rks) || rks.isEmpty()) {
            return null;
        }
        return new String[]{exchange.toString(), rks.get(0).toString()};
    }
}
