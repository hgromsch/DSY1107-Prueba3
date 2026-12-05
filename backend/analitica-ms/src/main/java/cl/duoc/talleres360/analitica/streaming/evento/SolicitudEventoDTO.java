package cl.duoc.talleres360.analitica.streaming.evento;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

/**
 * Evento del tópico talleres360.solicitudes.eventos (clave = tallerId).
 *
 * Contrato de streaming, distinto al mensaje de RabbitMQ: lleva SOLO lo que
 * la analítica necesita (sin correos ni comentarios: datos personales
 * mínimos) y una foto de los cupos del taller, para que el consumidor calcule
 * la ocupación sin llamar a talleres-ms.
 *
 * @param eventoId          UUID único: permite descartar duplicados (idempotencia)
 * @param version           versión del esquema, para evolucionar el contrato sin romper consumidores
 * @param tipo              SOLICITUD_CREADA | SOLICITUD_APROBADA | SOLICITUD_RECHAZADA | TALLER_PUBLICADO
 * @param ocurridoEn        cuándo pasó (no cuándo se publicó): ordena series de tiempo
 * @param origen            microservicio productor
 * @param tallerId          clave de partición: todos los eventos de un taller caen en la misma partición, en orden
 * @param cuposTotales      foto del taller al momento del hecho
 * @param cuposDisponibles  idem (después del cambio)
 * @param solicitudId       null en TALLER_PUBLICADO
 * @param estadoSolicitud   estado resultante de la solicitud
 * @param fechaSolicitud    para medir el tiempo de resolución (aprobación/rechazo - solicitud)
 */
public record SolicitudEventoDTO(
        @NotBlank String eventoId,
        @NotNull @Min(1) Integer version,
        @NotBlank @Pattern(regexp = "SOLICITUD_CREADA|SOLICITUD_APROBADA|SOLICITUD_RECHAZADA|TALLER_PUBLICADO") String tipo,
        @NotNull Instant ocurridoEn,
        @NotBlank String origen,
        @NotNull Long tallerId,
        @NotBlank String tallerNombre,
        String categoria,
        @NotNull @PositiveOrZero Integer cuposTotales,
        @NotNull @PositiveOrZero Integer cuposDisponibles,
        Long solicitudId,
        String estadoSolicitud,
        Instant fechaSolicitud
) {
    public static final int VERSION_ACTUAL = 1;
}
