package cl.duoc.talleres360.notificaciones.mensajeria.productor;

import cl.duoc.talleres360.notificaciones.evento.ComprobanteEmitido;
import cl.duoc.talleres360.notificaciones.mensajeria.config.MensajeriaProperties;
import cl.duoc.talleres360.notificaciones.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.notificaciones.model.Comprobante;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.UUID;

/**
 * Productor de notificaciones-ms: anuncia "comprobante.emitido" en el topic
 * de eventos (lo recibe la cola de auditoría de talleres-ms).
 */
@Component
public class PublicadorEventos {

    private static final Logger log = LoggerFactory.getLogger(PublicadorEventos.class);
    static final String ORIGEN = "notificaciones-ms";

    private final RabbitTemplate rabbitTemplate;
    private final MensajeriaProperties props;

    public PublicadorEventos(RabbitTemplate rabbitTemplate, MensajeriaProperties props) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alEmitirComprobante(ComprobanteEmitido evento) {
        Comprobante c = evento.comprobante();
        EventoMensaje mensaje = new EventoMensaje(UUID.randomUUID().toString(), "COMPROBANTE_EMITIDO",
                Instant.now(), ORIGEN, c.getSolicitudId(), c.getTallerId(), c.getTallerNombre(),
                c.getSolicitanteSub(), c.getSolicitanteEmail(), null, null, c.getCodigo());
        String exchange = props.exchanges().eventos();
        String routingKey = props.routingKeys().comprobanteEmitido();
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, mensaje, m -> {
                m.getMessageProperties().setMessageId(mensaje.eventoId());
                m.getMessageProperties().setHeader("x-origen", ORIGEN);
                return m;
            }, new CorrelationData(mensaje.eventoId()));
            log.info("[PRODUCTOR] COMPROBANTE_EMITIDO {} -> exchange={} routingKey={}", c.getCodigo(), exchange, routingKey);
        } catch (AmqpException e) {
            log.error("[PRODUCTOR] No se pudo anunciar el comprobante {}: {}", c.getCodigo(), e.getMessage());
        }
    }
}
