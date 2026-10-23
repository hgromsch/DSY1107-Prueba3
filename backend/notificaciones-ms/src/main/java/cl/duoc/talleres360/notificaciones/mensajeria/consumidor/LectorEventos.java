package cl.duoc.talleres360.notificaciones.mensajeria.consumidor;

import cl.duoc.talleres360.notificaciones.mensajeria.mensaje.EventoMensaje;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Convierte el cuerpo JSON en {@link EventoMensaje}. Se hace aquí y no con el
 * MessageConverter del listener para que un JSON inválido sea un error
 * controlado (MensajeInvalidoException -> DLQ) y no una excepción del contenedor.
 */
@Component
public class LectorEventos {

    private final ObjectMapper objectMapper;

    public LectorEventos(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public EventoMensaje leer(Message mensaje) {
        EventoMensaje evento;
        try {
            evento = objectMapper.readValue(mensaje.getBody(), EventoMensaje.class);
        } catch (IOException e) {
            throw new MensajeInvalidoException("El cuerpo no es un EventoMensaje JSON válido", e);
        }
        if (evento == null || isBlank(evento.eventoId()) || isBlank(evento.tipo())) {
            throw new MensajeInvalidoException("El evento no trae eventoId o tipo");
        }
        return evento;
    }

    private static boolean isBlank(String valor) {
        return valor == null || valor.isBlank();
    }
}
