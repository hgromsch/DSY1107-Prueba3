package cl.duoc.talleres360.admin.dto;

import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import jakarta.validation.constraints.NotNull;

/** POST /api/admin/exchanges */
public record CrearExchangeRequest(
        @NombreRecurso String nombre,
        @NotNull TipoExchange tipo,
        Boolean durable
) {
    public boolean esDurable() {
        return durable == null || durable;
    }
}
