package cl.duoc.talleres360.exception;

/** Se lanza cuando una operación no es válida para el estado actual de la solicitud o el taller. */
public class EstadoInvalidoException extends RuntimeException {
    public EstadoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
