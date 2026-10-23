package cl.duoc.talleres360.dto;

import cl.duoc.talleres360.model.EstadoSolicitud;
import cl.duoc.talleres360.model.SolicitudParticipacion;

import java.time.Instant;

public record SolicitudResponse(
        Long id,
        Long tallerId,
        String tallerNombre,
        String solicitanteEmail,
        EstadoSolicitud estado,
        Instant fechaSolicitud,
        Instant fechaResolucion,
        String aprobadorEmail,
        String comentario
) {
    public static SolicitudResponse desde(SolicitudParticipacion solicitud) {
        return new SolicitudResponse(
                solicitud.getId(),
                solicitud.getTaller().getId(),
                solicitud.getTaller().getNombre(),
                solicitud.getSolicitanteEmail(),
                solicitud.getEstado(),
                solicitud.getFechaSolicitud(),
                solicitud.getFechaResolucion(),
                solicitud.getAprobadorEmail(),
                solicitud.getComentario()
        );
    }
}
