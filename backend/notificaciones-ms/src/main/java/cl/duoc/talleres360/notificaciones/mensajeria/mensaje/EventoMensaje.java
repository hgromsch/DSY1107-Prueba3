package cl.duoc.talleres360.notificaciones.mensajeria.mensaje;

import java.time.Instant;

/**
 * Contrato JSON que viaja por RabbitMQ entre los microservicios de
 * Talleres360. Es el mismo en talleres-ms, notificaciones-ms y
 * rabbit-admin-ms: "eventoId" permite a los consumidores descartar
 * duplicados (idempotencia) cuando un mensaje se reentrega.
 */
public record EventoMensaje(
        String eventoId,
        String tipo,
        Instant ocurridoEn,
        String origen,
        Long solicitudId,
        Long tallerId,
        String tallerNombre,
        String solicitanteSub,
        String solicitanteEmail,
        String aprobadorEmail,
        String comentario,
        String detalle
) {
}
