package cl.duoc.talleres360.mensajeria.productor;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.mensajeria.config.MensajeriaProperties;
import cl.duoc.talleres360.mensajeria.mensaje.EventoMensaje;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Productor: traduce los eventos de dominio a mensajes RabbitMQ.
 *
 * Se ejecuta DESPUÉS del commit (AFTER_COMMIT): nunca se anuncia una
 * solicitud que finalmente no se guardó, y si el broker no está disponible
 * la operación REST ya terminó bien — la lógica existente no se ve afectada.
 */
@Component
public class PublicadorEventos {

    private static final Logger log = LoggerFactory.getLogger(PublicadorEventos.class);
    static final String ORIGEN = "talleres-ms";

    private final RabbitTemplate rabbitTemplate;
    private final MensajeriaProperties props;

    public PublicadorEventos(RabbitTemplate rabbitTemplate, MensajeriaProperties props) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alOcurrir(EventoDominio evento) {
        EventoMensaje mensaje = aMensaje(evento);
        enviar(props.exchanges().eventos(), routingKeyDe(evento.tipo()), mensaje);

        // Ruta 2 (direct): una solicitud aprobada además ordena emitir el
        // comprobante de inscripción, que genera notificaciones-ms.
        if (evento.tipo() == TipoEvento.SOLICITUD_APROBADA) {
            enviar(props.exchanges().documentos(), props.routingKeys().comprobanteInscripcion(), mensaje);
        }
    }

    String routingKeyDe(TipoEvento tipo) {
        var rk = props.routingKeys();
        return switch (tipo) {
            case SOLICITUD_CREADA -> rk.solicitudCreada();
            case SOLICITUD_APROBADA -> rk.solicitudAprobada();
            case SOLICITUD_RECHAZADA -> rk.solicitudRechazada();
            case TALLER_PUBLICADO -> rk.tallerPublicado();
        };
    }

    private void enviar(String exchange, String routingKey, EventoMensaje mensaje) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, mensaje, m -> {
                m.getMessageProperties().setMessageId(mensaje.eventoId());
                m.getMessageProperties().setHeader("x-origen", ORIGEN);
                return m;
            }, new CorrelationData(mensaje.eventoId() + "@" + routingKey));
            log.info("[PRODUCTOR] {} -> exchange={} routingKey={} eventoId={}",
                    mensaje.tipo(), exchange, routingKey, mensaje.eventoId());
        } catch (AmqpException e) {
            // El broker no respondió: se deja constancia en el log (CloudWatch)
            // sin propagar el error a la respuesta HTTP que ya se confirmó.
            log.error("[PRODUCTOR] No se pudo publicar {} en {} ({}): {}",
                    mensaje.eventoId(), exchange, routingKey, e.getMessage());
        }
    }

    private EventoMensaje aMensaje(EventoDominio e) {
        return new EventoMensaje(e.eventoId(), e.tipo().name(), e.ocurridoEn(), ORIGEN,
                e.solicitudId(), e.tallerId(), e.tallerNombre(), e.solicitanteSub(),
                e.solicitanteEmail(), e.aprobadorEmail(), e.comentario(), null);
    }
}
