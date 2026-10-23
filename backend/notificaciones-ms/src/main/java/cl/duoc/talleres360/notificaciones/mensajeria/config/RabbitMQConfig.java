package cl.duoc.talleres360.notificaciones.mensajeria.config;

import cl.duoc.talleres360.notificaciones.mensajeria.config.MensajeriaProperties.ColaConDlq;
import cl.duoc.talleres360.notificaciones.mensajeria.productor.ManejadorMensajesNoEntregados;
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
 * Topología RabbitMQ de notificaciones-ms (beans Queue / Exchange / Binding).
 *
 * <pre>
 *  [CONSUME] talleres360.notificaciones <── "solicitud.*" ── talleres360.eventos (topic)
 *              └─ falla ──> talleres360.dlx ──"notificaciones"──> talleres360.notificaciones.dlq
 *  [CONSUME] talleres360.comprobantes   <── "comprobante.inscripcion" ── talleres360.documentos (direct)
 *              └─ falla ──> talleres360.dlx ──"comprobantes"──> talleres360.comprobantes.dlq
 *  [PRODUCE] talleres360.eventos (topic)   comprobante.emitido
 *  [NO ENTREGADOS] ──> talleres360.dlx ──"no-enrutable"──> talleres360.no-enrutables.dlq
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

    @Bean
    public TopicExchange eventosExchange() {
        return ExchangeBuilder.topicExchange(props.exchanges().eventos()).durable(true).build();
    }

    @Bean
    public DirectExchange documentosExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().documentos()).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().deadLetter()).durable(true).build();
    }

    // ===================== Caso de uso 1: notificar al solicitante (topic) =====================

    @Bean
    public Queue colaNotificaciones() {
        return colaDeTrabajo(props.colas().notificaciones());
    }

    @Bean
    public Queue colaNotificacionesDlq() {
        return dlq(props.colas().notificaciones().dlq());
    }

    @Bean
    public Binding bindingNotificaciones() {
        return BindingBuilder.bind(colaNotificaciones()).to(eventosExchange())
                .with(props.colas().notificaciones().patron());
    }

    @Bean
    public Binding bindingNotificacionesDlq() {
        return BindingBuilder.bind(colaNotificacionesDlq()).to(deadLetterExchange())
                .with(props.colas().notificaciones().dlqRoutingKey());
    }

    // ===================== Caso de uso 2: emitir comprobante de inscripción (direct) =====================

    @Bean
    public Queue colaComprobantes() {
        return colaDeTrabajo(props.colas().comprobantes());
    }

    @Bean
    public Queue colaComprobantesDlq() {
        return dlq(props.colas().comprobantes().dlq());
    }

    @Bean
    public Binding bindingComprobantes() {
        return BindingBuilder.bind(colaComprobantes()).to(documentosExchange())
                .with(props.colas().comprobantes().patron());
    }

    @Bean
    public Binding bindingComprobantesDlq() {
        return BindingBuilder.bind(colaComprobantesDlq()).to(deadLetterExchange())
                .with(props.colas().comprobantes().dlqRoutingKey());
    }

    // ===================== Mensajes no entregados =====================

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

    /** Cola quorum replicada en el clúster, con DLX y límite de reentregas. */
    private Queue colaDeTrabajo(ColaConDlq cola) {
        return QueueBuilder.durable(cola.nombre())
                .quorum()
                .deliveryLimit(props.politica().maxEntregas())
                .deadLetterExchange(props.exchanges().deadLetter())
                .deadLetterRoutingKey(cola.dlqRoutingKey())
                .build();
    }

    private Queue dlq(String nombre) {
        return QueueBuilder.durable(nombre)
                .quorum()
                .ttl((int) props.politica().dlqTtlMs())
                .maxLength(props.politica().dlqMaxLength())
                .build();
    }
}
