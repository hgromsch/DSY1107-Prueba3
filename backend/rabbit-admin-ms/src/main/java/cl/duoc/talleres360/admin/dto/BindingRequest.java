package cl.duoc.talleres360.admin.dto;

import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import cl.duoc.talleres360.admin.validacion.RoutingKey;

/** POST /api/admin/bindings — enlaza una cola a un exchange con una routing/binding key. */
public record BindingRequest(
        @NombreRecurso String exchange,
        @NombreRecurso String cola,
        @RoutingKey String routingKey
) {
}
