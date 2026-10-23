package cl.duoc.talleres360.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record TallerRequest(
        @NotBlank String nombre,
        String descripcion,
        String categoria,
        @Positive Integer cupos,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        String lugar
) {
}
