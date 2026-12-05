package cl.duoc.talleres360.analitica.streaming.evento;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

/**
 * Evento del tópico COMPACTADO talleres360.ocupacion.talleres (clave = tallerId).
 * Representa el ESTADO actual de un taller, no un hecho: por eso Kafka puede
 * descartar los valores viejos de la misma clave y quedarse con el último.
 *
 * @param eventoId       "ocupacion:" + eventoId de origen: determinístico, así un
 *                       reintento produce el mismo id y el consumidor lo deduplica
 * @param eventoOrigenId evento del stream de solicitudes que provocó este estado (trazabilidad)
 * @param pendientes     solicitudes esperando resolución: presión de demanda
 * @param ocupacionPct   cupos tomados / cupos totales
 * @param demandaPct     (cupos tomados + pendientes) / cupos totales; puede pasar de 100
 * @param nivelDemanda   BAJA | MEDIA | ALTA | AGOTADO
 * @param nivelAnterior  nivel antes de este cambio: el consumidor detecta transiciones sin guardar estado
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
    public static final int VERSION_ACTUAL = 1;
}
