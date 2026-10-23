package cl.duoc.talleres360.notificaciones.mensajeria.consumidor.notificacion;

import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.ConsumidorConAck;
import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.LectorEventos;
import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.MensajeInvalidoException;
import cl.duoc.talleres360.notificaciones.service.NotificacionService;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Dominio NOTIFICACIONES: avisa al solicitante cada cambio de su solicitud
 * (solicitud.creada / aprobada / rechazada, vía exchange topic).
 */
@Component
public class NotificacionListener extends ConsumidorConAck {

    private final LectorEventos lector;
    private final NotificacionService notificacionService;

    public NotificacionListener(LectorEventos lector, NotificacionService notificacionService) {
        this.lector = lector;
        this.notificacionService = notificacionService;
    }

    @RabbitListener(id = "notificaciones-listener", queues = "${mensajeria.colas.notificaciones.nombre}")
    public void recibir(Message mensaje, Channel canal) throws IOException {
        consumir(mensaje, canal);
    }

    @Override
    protected void procesar(Message mensaje) {
        var evento = lector.leer(mensaje);
        if (evento.solicitanteSub() == null || evento.tallerNombre() == null) {
            throw new MensajeInvalidoException("El evento " + evento.eventoId() + " no indica solicitante o taller");
        }
        notificacionService.notificarCambioDeSolicitud(evento);
    }
}
