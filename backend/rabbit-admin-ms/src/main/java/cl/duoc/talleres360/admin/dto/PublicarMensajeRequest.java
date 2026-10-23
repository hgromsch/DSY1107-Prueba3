package cl.duoc.talleres360.admin.dto;

import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import cl.duoc.talleres360.admin.validacion.RoutingKey;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * POST /api/admin/messages — publica un mensaje de prueba. El payload se
 * envía tal cual (sin validar que sea JSON) para poder demostrar que un
 * mensaje inválido termina en la DLQ de la cola destino.
 */
public record PublicarMensajeRequest(
        @NombreRecurso String exchange,
        @RoutingKey String routingKey,
        @NotNull @Size(max = 10_000) String payload
) {
}
