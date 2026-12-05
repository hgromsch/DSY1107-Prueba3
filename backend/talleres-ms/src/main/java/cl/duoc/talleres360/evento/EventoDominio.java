package cl.duoc.talleres360.evento;

import cl.duoc.talleres360.model.SolicitudParticipacion;
import cl.duoc.talleres360.model.Taller;

import java.time.Instant;
import java.util.UUID;

/**
 * Hecho de negocio ya ocurrido. Los servicios de dominio solo lo publican con
 * ApplicationEventPublisher: no saben si después viaja por RabbitMQ, por otro
 * broker o por ninguno (eso lo decide la capa de mensajería).
 */
public record EventoDominio(
        String eventoId,
        TipoEvento tipo,
        Instant ocurridoEn,
        Long solicitudId,
        Long tallerId,
        String tallerNombre,
        String solicitanteSub,
        String solicitanteEmail,
        String aprobadorEmail,
        String comentario,
        // EP5: foto del taller al momento del hecho, para el flujo de streaming
        // (analitica-ms calcula la ocupación sin consultar a talleres-ms).
        String categoria,
        Integer cuposTotales,
        Integer cuposDisponibles,
        String estadoSolicitud,
        Instant fechaSolicitud
) {

    public static EventoDominio deSolicitud(TipoEvento tipo, SolicitudParticipacion solicitud) {
        return new EventoDominio(
                UUID.randomUUID().toString(), tipo, Instant.now(),
                solicitud.getId(),
                solicitud.getTaller().getId(),
                solicitud.getTaller().getNombre(),
                solicitud.getSolicitanteSub(),
                solicitud.getSolicitanteEmail(),
                solicitud.getAprobadorEmail(),
                solicitud.getComentario(),
                solicitud.getTaller().getCategoria(),
                solicitud.getTaller().getCupos(),
                solicitud.getTaller().getCuposDisponibles(),
                solicitud.getEstado().name(),
                solicitud.getFechaSolicitud());
    }

    public static EventoDominio deTaller(TipoEvento tipo, Taller taller) {
        return new EventoDominio(
                UUID.randomUUID().toString(), tipo, Instant.now(),
                null, taller.getId(), taller.getNombre(), null, null, null, null,
                taller.getCategoria(), taller.getCupos(), taller.getCuposDisponibles(), null, null);
    }
}
