package cl.duoc.talleres360.notificaciones.mensajeria.consumidor;

/**
 * Error recuperable: una dependencia (base de datos, otro servicio) falló de
 * forma transitoria. El mensaje se reencola y se vuelve a intentar.
 */
public class ErrorRecuperableException extends RuntimeException {
    public ErrorRecuperableException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
