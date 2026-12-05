package cl.duoc.talleres360.notificaciones.controller;

import cl.duoc.talleres360.notificaciones.model.Comprobante;
import cl.duoc.talleres360.notificaciones.model.Notificacion;
import cl.duoc.talleres360.notificaciones.security.UsuarioAutenticado;
import cl.duoc.talleres360.notificaciones.service.ComprobanteService;
import cl.duoc.talleres360.notificaciones.service.NotificacionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Bandeja del usuario autenticado: solo ve lo suyo (filtra por el "sub" del
 * JWT, nunca por un parámetro que mande el front).
 */
@RestController
public class NotificacionController {

    private final NotificacionService notificacionService;
    private final ComprobanteService comprobanteService;

    public NotificacionController(NotificacionService notificacionService, ComprobanteService comprobanteService) {
        this.notificacionService = notificacionService;
        this.comprobanteService = comprobanteService;
    }

    @GetMapping("/api/notificaciones/mias")
    @PreAuthorize("hasAuthority('SCOPE_notificaciones/read')")
    public List<Notificacion> misNotificaciones(JwtAuthenticationToken auth) {
        return notificacionService.deUsuario(UsuarioAutenticado.sub(auth));
    }

    @GetMapping("/api/comprobantes/mios")
    @PreAuthorize("hasAuthority('SCOPE_notificaciones/read')")
    public List<Comprobante> misComprobantes(JwtAuthenticationToken auth) {
        return comprobanteService.deUsuario(UsuarioAutenticado.sub(auth));
    }

    /** EP5: alertas de ocupación generadas por el streaming de Kafka (aprobadores y administradores). */
    @GetMapping("/api/notificaciones/alertas")
    @PreAuthorize("hasAuthority('SCOPE_analitica/read')")
    public List<Notificacion> alertasDeOcupacion() {
        return notificacionService.alertasDeOcupacion();
    }
}
