package cl.duoc.talleres360.kafkaadmin.exception;

/** Intento de eliminar un recurso del que depende el sistema (lista kafka-admin.protegidos). */
public class RecursoProtegidoException extends RuntimeException {
    public RecursoProtegidoException(String nombre) {
        super("'" + nombre + "' es parte de la topología de Talleres360 y no se puede eliminar desde la API");
    }
}
