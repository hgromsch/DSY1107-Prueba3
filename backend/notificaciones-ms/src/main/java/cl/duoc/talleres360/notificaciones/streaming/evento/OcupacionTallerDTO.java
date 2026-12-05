package cl.duoc.talleres360.notificaciones.streaming.evento;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

/**
 * Estado de ocupación de un taller, tópico compactado talleres360.ocupacion.talleres
 * (clave = tallerId). Lo produce analitica-ms; aquí se usa para alertar a los
 * aprobadores cuando un taller pasa a demanda ALTA o se AGOTA.
 */
public record OcupacionTallerDTO(
        @NotBlank String eventoId,
        @NotNull @Min(1) Integer version,
        @NotBlank String eventoOrigenId,
        @NotNull Long tallerId,
        @NotBlank String tallerNombre,
        @NotNull @Min(0) Integer cuposTotales,
        @NotNull @Min(0) Integer cuposDisponibles,
        @NotNull @Min(0) Integer pendientes,
        @NotNull @Min(0) @Max(100) Integer ocupacionPct,
        @NotNull @Min(0) Integer demandaPct,
        @NotBlank @Pattern(regexp = "BAJA|MEDIA|ALTA|AGOTADO") String nivelDemanda,
        String nivelAnterior,
        @NotNull Instant calculadoEn
) {
}
