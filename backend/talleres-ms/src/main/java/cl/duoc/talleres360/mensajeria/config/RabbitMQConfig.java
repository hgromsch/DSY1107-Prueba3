package cl.duoc.talleres360.mensajeria.config;

import cl.duoc.talleres360.mensajeria.productor.ManejadorMensajesNoEntregados;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Toda la topología RabbitMQ que usa talleres-ms, declarada como beans
 * (RabbitAdmin los crea en el broker al conectarse). Ninguna clase de
 * negocio declara colas ni exchanges: solo esta.
 *
 * <pre>
 *  Rutas de mensajería de este microservicio
 *  ─────────────────────────────────────────
 *  [PRODUCE] talleres360.eventos (topic)     solicitud.creada | solicitud.aprobada |
 *                                            solicitud.rechazada | taller.publicado
 *  [PRODUCE] talleres360.documentos (direct) comprobante.inscripcion
 *  [CONSUME] talleres360.auditoria  <── "#" ── talleres360.eventos
 *              └─ falla ──> talleres360.dlx ──"auditoria"──> talleres360.auditoria.dlq
 *  [NO ENTREGADOS] mensaje sin cola destino ──> talleres360.dlx ──"no-enrutable"──>
 *                  talleres360.no-enrutables.dlq
 * </pre>
 */
@Configuration
@EnableConfigurationProperties(MensajeriaProperties.class)
public class RabbitMQConfig {

    private final MensajeriaProperties props;

    public RabbitMQConfig(MensajeriaProperties props) {
        this.props = props;
    }

    // ===================== Exchanges =====================

    /** Topic: un evento puede interesar a varios consumidores según el patrón de su binding. */
    @Bean
    public TopicExchange eventosExchange() {
        return ExchangeBuilder.topicExchange(props.exchanges().eventos()).durable(true).build();
    }

    /** Direct: una orden de trabajo concreta (generar el comprobante) va a una sola cola. */
    @Bean
    public DirectExchange documentosExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().documentos()).durable(true).build();
    }

    /** DLX compartido: cada cola de trabajo reenvía aquí lo que no pudo procesar. */
    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().deadLetter()).durable(true).build();
    }

    // ===================== Caso de uso: auditoría de eventos =====================

    /**
     * Cola quorum (replicada en los 2 nodos del clúster). x-delivery-limit
     * hace que el broker mande el mensaje a la DLQ cuando un error
     * recuperable se repite más de "max-entregas" veces.
     */
    @Bean
    public Queue colaAuditoria() {
        var cola = props.colas().auditoria();
        return QueueBuilder.durable(cola.nombre())
                .quorum()
                .deliveryLimit(props.politica().maxEntregas())
                .deadLetterExchange(props.exchanges().deadLetter())
                .deadLetterRoutingKey(cola.dlqRoutingKey())
                .build();
    }

    @Bean
    public Queue colaAuditoriaDlq() {
        return dlq(props.colas().auditoria().dlq());
    }

    @Bean
    public Binding bindingAuditoria() {
        return BindingBuilder.bind(colaAuditoria()).to(eventosExchange()).with(props.colas().auditoria().patron());
    }

    @Bean
    public Binding bindingAuditoriaDlq() {
        return BindingBuilder.bind(colaAuditoriaDlq()).to(deadLetterExchange())
                .with(props.colas().auditoria().dlqRoutingKey());
    }

    // ===================== Mensajes no entregados (sin cola destino) =====================

    @Bean
    public Queue colaNoEnrutables() {
        return dlq(props.colas().noEnrutables().nombre());
    }

    @Bean
    public Binding bindingNoEnrutables() {
        return BindingBuilder.bind(colaNoEnrutables()).to(deadLetterExchange())
                .with(props.routingKeys().noEnrutable());
    }

    // ===================== Productor: serialización y confirmaciones =====================

    /**
     * El conversor JSON se asigna SOLO al RabbitTemplate (productor). Si fuera
     * un bean, Spring Boot también lo pondría en los listeners y un JSON
     * inválido fallaría dentro del contenedor, antes de ConsumidorConAck, sin
     * ack ni nack. Los consumidores reciben el Message crudo y lo valida LectorEventos.
     */
    @Bean
    public RabbitTemplateCustomizer configuracionDelProductor(ManejadorMensajesNoEntregados manejador,
                                                              ObjectMapper objectMapper) {
        return template -> {
            template.setMessageConverter(new Jackson2JsonMessageConverter(objectMapper));
            template.setConfirmCallback(manejador);
            template.setReturnsCallback(manejador);
        };
    }

    /** Las DLQ retienen los mensajes fallidos 7 días para revisarlos o reprocesarlos. */
    private Queue dlq(String nombre) {
        return QueueBuilder.durable(nombre)
                .quorum()
                .ttl((int) props.politica().dlqTtlMs())
                .maxLength(props.politica().dlqMaxLength())
                .build();
    }
}
