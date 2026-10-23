package cl.duoc.talleres360.dto;

import jakarta.validation.constraints.NotNull;

public record SolicitudRequest(
        @NotNull Long tallerId
) {
}
