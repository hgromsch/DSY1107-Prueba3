package cl.duoc.talleres360.notificaciones.streaming.consumidor;

/**
 * Payload que nunca va a poder procesarse (campos faltantes o fuera de rango).
 * Está registrada como NO reintentable: va directo al Dead Letter Topic.
 */
public class EventoInvalidoException extends RuntimeException {
    public EventoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
