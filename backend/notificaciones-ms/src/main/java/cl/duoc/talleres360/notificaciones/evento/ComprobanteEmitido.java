package cl.duoc.talleres360.notificaciones.evento;

import cl.duoc.talleres360.notificaciones.model.Comprobante;

/** Evento de dominio: se emitió un comprobante. La mensajería lo anuncia después del commit. */
public record ComprobanteEmitido(Comprobante comprobante) {
}
