package cl.duoc.talleres360.notificaciones.mensajeria.productor;

import cl.duoc.talleres360.notificaciones.mensajeria.config.MensajeriaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mensajes que el broker no pudo entregar:
 * <ul>
 *   <li><b>Devueltos</b> (mandatory=true y ninguna cola enlazada a esa routing key):
 *   se registran en el log y se reenvían al DLX con la routing key
 *   "no-enrutable", que termina en la DLQ talleres360.no-enrutables.dlq.</li>
 *   <li><b>Rechazados</b> por el broker (publisher confirm = nack): se registran en el log.</li>
 * </ul>
 */
@Component
public class ManejadorMensajesNoEntregados implements RabbitTemplate.ReturnsCallback, RabbitTemplate.ConfirmCallback {

    private static final Logger log = LoggerFactory.getLogger(ManejadorMensajesNoEntregados.class);

    // Los callbacks corren en el hilo de I/O de la conexión: reenviar desde ahí
    // puede bloquearla, así que el reenvío se delega a un hilo propio.
    private final ExecutorService reenvios = Executors.newSingleThreadExecutor(r -> new Thread(r, "reenvio-dlq"));
    private final ObjectProvider<RabbitTemplate> rabbitTemplate;
    private final MensajeriaProperties props;

    public ManejadorMensajesNoEntregados(ObjectProvider<RabbitTemplate> rabbitTemplate, MensajeriaProperties props) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
    }

    @Override
    public void returnedMessage(ReturnedMessage devuelto) {
        Message mensaje = devuelto.getMessage();
        if (props.exchanges().deadLetter().equals(devuelto.getExchange())) {
            // Ni siquiera la DLQ de no enrutables existe: reenviar crearía un bucle.
            log.error("[NO ENTREGADO] Se perdió {}: la DLQ de no enrutables no existe ({})",
                    mensaje.getMessageProperties().getMessageId(), devuelto.getReplyText());
            return;
        }
        log.error("[NO ENTREGADO] exchange={} routingKey={} motivo={} {} messageId={} -> se envía a {}",
                devuelto.getExchange(), devuelto.getRoutingKey(), devuelto.getReplyCode(), devuelto.getReplyText(),
                mensaje.getMessageProperties().getMessageId(), props.colas().noEnrutables().nombre());

        mensaje.getMessageProperties().setHeader("x-exchange-original", devuelto.getExchange());
        mensaje.getMessageProperties().setHeader("x-routing-key-original", devuelto.getRoutingKey());
        mensaje.getMessageProperties().setHeader("x-motivo", devuelto.getReplyText());
        reenvios.submit(() -> rabbitTemplate.getObject().send(
                props.exchanges().deadLetter(), props.routingKeys().noEnrutable(), mensaje));
    }

    @Override
    public void confirm(CorrelationData correlacion, boolean ack, String causa) {
        if (!ack) {
            log.error("[NO ENTREGADO] El broker rechazó la publicación {}: {}",
                    correlacion != null ? correlacion.getId() : "?", causa);
        } else if (log.isDebugEnabled()) {
            log.debug("[CONFIRMADO] {}", correlacion != null ? correlacion.getId() : "?");
        }
    }
}
