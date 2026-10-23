package cl.duoc.talleres360.mensajeria.consumidor.auditoria;

import cl.duoc.talleres360.mensajeria.consumidor.ConsumidorConAck;
import cl.duoc.talleres360.mensajeria.consumidor.LectorEventos;
import cl.duoc.talleres360.service.AuditoriaService;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Dominio AUDITORÍA: guarda en la base de datos cada evento que circula por
 * el exchange topic talleres360.eventos (binding "#"), venga del
 * microservicio que venga. Es la bitácora que consulta el aprobador.
 */
@Component
public class AuditoriaListener extends ConsumidorConAck {

    private final LectorEventos lector;
    private final AuditoriaService auditoriaService;

    public AuditoriaListener(LectorEventos lector, AuditoriaService auditoriaService) {
        this.lector = lector;
        this.auditoriaService = auditoriaService;
    }

    @RabbitListener(id = "auditoria-listener", queues = "${mensajeria.colas.auditoria.nombre}")
    public void recibir(Message mensaje, Channel canal) throws IOException {
        consumir(mensaje, canal);
    }

    @Override
    protected void procesar(Message mensaje) {
        var evento = lector.leer(mensaje);
        var props = mensaje.getMessageProperties();
        auditoriaService.registrar(evento, props.getReceivedExchange(), props.getReceivedRoutingKey(),
                new String(mensaje.getBody(), StandardCharsets.UTF_8));
    }
}
