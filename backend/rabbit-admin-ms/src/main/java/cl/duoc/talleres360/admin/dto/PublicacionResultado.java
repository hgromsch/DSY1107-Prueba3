package cl.duoc.talleres360.admin.dto;

/**
 * confirmado: el broker aceptó el mensaje (publisher confirm).
 * enrutado: llegó al menos a una cola; si es false, se envió a la DLQ de no enrutables.
 */
public record PublicacionResultado(String messageId, String exchange, String routingKey,
                                   boolean confirmado, boolean enrutado) {
}
