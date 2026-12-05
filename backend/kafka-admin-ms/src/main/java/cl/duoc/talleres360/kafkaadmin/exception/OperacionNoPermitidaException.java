package cl.duoc.talleres360.kafkaadmin.exception;

/** La operación existe pero el estado actual no la permite (409), p. ej. resetear un grupo activo. */
public class OperacionNoPermitidaException extends RuntimeException {
    public OperacionNoPermitidaException(String mensaje) {
        super(mensaje);
    }
}
