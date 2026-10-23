package cl.duoc.talleres360.notificaciones.mensajeria.consumidor.comprobante;

import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.ConsumidorConAck;
import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.LectorEventos;
import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.MensajeInvalidoException;
import cl.duoc.talleres360.notificaciones.service.ComprobanteService;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Dominio DOCUMENTOS: genera el comprobante (ticket) de inscripción cuando
 * talleres-ms ordena "comprobante.inscripcion" por el exchange direct.
 */
@Component
public class ComprobanteListener extends ConsumidorConAck {

    private final LectorEventos lector;
    private final ComprobanteService comprobanteService;

    public ComprobanteListener(LectorEventos lector, ComprobanteService comprobanteService) {
        this.lector = lector;
        this.comprobanteService = comprobanteService;
    }

    @RabbitListener(id = "comprobantes-listener", queues = "${mensajeria.colas.comprobantes.nombre}")
    public void recibir(Message mensaje, Channel canal) throws IOException {
        consumir(mensaje, canal);
    }

    @Override
    protected void procesar(Message mensaje) {
        var evento = lector.leer(mensaje);
        if (evento.solicitudId() == null || evento.solicitanteSub() == null) {
            throw new MensajeInvalidoException("La orden " + evento.eventoId() + " no trae solicitudId o solicitante");
        }
        comprobanteService.emitir(evento);
    }
}
