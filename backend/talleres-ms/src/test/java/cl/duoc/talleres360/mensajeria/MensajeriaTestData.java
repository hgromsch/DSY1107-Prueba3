package cl.duoc.talleres360.mensajeria;

import cl.duoc.talleres360.mensajeria.config.MensajeriaProperties;
import cl.duoc.talleres360.mensajeria.config.MensajeriaProperties.*;

/** Los mismos nombres de application.yml, para pruebas sin levantar Spring. */
public final class MensajeriaTestData {

    private MensajeriaTestData() {
    }

    public static MensajeriaProperties propiedades() {
        return new MensajeriaProperties(
                new Exchanges("talleres360.eventos", "talleres360.documentos", "talleres360.dlx"),
                new RoutingKeys("solicitud.creada", "solicitud.aprobada", "solicitud.rechazada",
                        "taller.publicado", "comprobante.inscripcion", "no-enrutable"),
                new Colas(
                        new ColaConDlq("talleres360.auditoria", "#", "talleres360.auditoria.dlq", "auditoria"),
                        new ColaSimple("talleres360.no-enrutables.dlq")),
                new Politica(3, 604800000L, 10000));
    }
}
