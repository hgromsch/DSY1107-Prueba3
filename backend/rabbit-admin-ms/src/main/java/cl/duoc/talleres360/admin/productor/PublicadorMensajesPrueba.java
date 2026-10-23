package cl.duoc.talleres360.admin.productor;

import cl.duoc.talleres360.admin.cliente.RabbitManagementClient;
import cl.duoc.talleres360.admin.dto.PublicacionResultado;
import cl.duoc.talleres360.admin.dto.PublicarMensajeRequest;
import cl.duoc.talleres360.admin.exception.RecursoNoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Productor del administrador: publica mensajes de prueba y espera la
 * confirmación del broker para informar si el mensaje fue aceptado y si
 * llegó a alguna cola (o terminó en la DLQ de no enrutables).
 */
@Component
public class PublicadorMensajesPrueba {

    private static final Logger log = LoggerFactory.getLogger(PublicadorMensajesPrueba.class);

    private final RabbitTemplate rabbitTemplate;
    private final RabbitManagementClient management;

    public PublicadorMensajesPrueba(RabbitTemplate rabbitTemplate, RabbitManagementClient management) {
        this.rabbitTemplate = rabbitTemplate;
        this.management = management;
    }

    public PublicacionResultado publicar(PublicarMensajeRequest req) {
        if (!management.existeExchange(req.exchange())) {
            throw new RecursoNoEncontradoException("No existe el exchange '" + req.exchange() + "'");
        }
        String messageId = UUID.randomUUID().toString();
        MessageProperties propiedades = new MessageProperties();
        propiedades.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        propiedades.setContentEncoding(StandardCharsets.UTF_8.name());
        propiedades.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        propiedades.setMessageId(messageId);
        propiedades.setHeader("x-origen", "rabbit-admin-ms");

        CorrelationData correlacion = new CorrelationData(messageId);
        rabbitTemplate.send(req.exchange(), req.routingKey(),
                new Message(req.payload().getBytes(StandardCharsets.UTF_8), propiedades), correlacion);

        boolean confirmado;
        try {
            confirmado = correlacion.getFuture().get(5, TimeUnit.SECONDS).isAck();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            confirmado = false;
        } catch (ExecutionException | TimeoutException e) {
            confirmado = false;
        }
        // Spring garantiza que getReturned() ya está asignado cuando llega la confirmación.
        boolean enrutado = correlacion.getReturned() == null;
        log.info("[PRODUCTOR] Mensaje de prueba {} -> {} [{}] confirmado={} enrutado={}",
                messageId, req.exchange(), req.routingKey(), confirmado, enrutado);
        return new PublicacionResultado(messageId, req.exchange(), req.routingKey(), confirmado, enrutado);
    }
}
