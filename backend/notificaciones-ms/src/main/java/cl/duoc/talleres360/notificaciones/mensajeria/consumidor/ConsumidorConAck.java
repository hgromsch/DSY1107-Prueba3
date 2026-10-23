package cl.duoc.talleres360.notificaciones.mensajeria.consumidor;

import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;

import java.io.IOException;

/**
 * Plantilla de confirmación manual (acknowledge-mode: manual) que comparten
 * todos los consumidores del microservicio. La subclase solo implementa
 * {@link #procesar(Message)}; aquí se decide qué hacer con el resultado:
 *
 * <table>
 *   <tr><th>Resultado</th><th>Acción</th><th>Destino</th></tr>
 *   <tr><td>OK</td><td>basicAck</td><td>se elimina de la cola</td></tr>
 *   <tr><td>{@link MensajeInvalidoException} (no recuperable)</td><td>basicNack requeue=false</td><td>DLQ inmediata</td></tr>
 *   <tr><td>{@link ErrorRecuperableException} / BD caída</td><td>basicNack requeue=true</td>
 *       <td>se reintenta; al superar x-delivery-limit el broker lo manda a la DLQ</td></tr>
 *   <tr><td>Cualquier otro error</td><td>basicNack requeue=false</td><td>DLQ (evita bucles infinitos)</td></tr>
 * </table>
 */
public abstract class ConsumidorConAck {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    /** Lógica de negocio del consumidor. Debe ser idempotente: un mensaje puede llegar más de una vez. */
    protected abstract void procesar(Message mensaje);

    protected final void consumir(Message mensaje, Channel canal) throws IOException {
        MessageProperties p = mensaje.getMessageProperties();
        long tag = p.getDeliveryTag();
        String cola = p.getConsumerQueue();
        long entrega = numeroDeEntrega(p);
        try {
            procesar(mensaje);
            canal.basicAck(tag, false);
            log.info("[ACK] cola={} messageId={} routingKey={} entrega={}",
                    cola, p.getMessageId(), p.getReceivedRoutingKey(), entrega);
        } catch (MensajeInvalidoException e) {
            canal.basicNack(tag, false, false);
            log.error("[NACK -> DLQ] cola={} messageId={} error NO recuperable: {}",
                    cola, p.getMessageId(), e.getMessage());
        } catch (ErrorRecuperableException | TransientDataAccessException
                 | RecoverableDataAccessException | CannotCreateTransactionException e) {
            canal.basicNack(tag, false, true);
            log.warn("[NACK -> REINTENTO] cola={} messageId={} entrega={} error recuperable: {}",
                    cola, p.getMessageId(), entrega, e.getMessage());
        } catch (RuntimeException e) {
            canal.basicNack(tag, false, false);
            log.error("[NACK -> DLQ] cola={} messageId={} error inesperado: {}",
                    cola, p.getMessageId(), e.toString(), e);
        }
    }

    /** Las colas quorum cuentan las reentregas en el header x-delivery-count. */
    private static long numeroDeEntrega(MessageProperties p) {
        Object conteo = p.getHeader("x-delivery-count");
        return conteo instanceof Number n ? n.longValue() + 1 : 1;
    }
}
