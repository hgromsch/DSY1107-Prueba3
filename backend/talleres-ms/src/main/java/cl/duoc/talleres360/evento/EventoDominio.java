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
        String comentario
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
                solicitud.getComentario());
    }

    public static EventoDominio deTaller(TipoEvento tipo, Taller taller) {
        return new EventoDominio(
                UUID.randomUUID().toString(), tipo, Instant.now(),
                null, taller.getId(), taller.getNombre(), null, null, null, null);
    }
}
