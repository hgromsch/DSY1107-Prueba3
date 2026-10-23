package cl.duoc.talleres360.notificaciones.mensajeria.consumidor;

/**
 * Error NO recuperable: el mensaje está mal formado o le faltan datos.
 * Reintentarlo daría siempre el mismo resultado, así que va directo a la DLQ.
 */
public class MensajeInvalidoException extends RuntimeException {
    public MensajeInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public MensajeInvalidoException(String mensaje) {
        super(mensaje);
    }
}
