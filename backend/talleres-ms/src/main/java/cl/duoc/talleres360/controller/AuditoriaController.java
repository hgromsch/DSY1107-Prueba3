package cl.duoc.talleres360.controller;

import cl.duoc.talleres360.model.EventoAuditoria;
import cl.duoc.talleres360.service.AuditoriaService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Bitácora de eventos que llegaron por la cola talleres360.auditoria. Mismo
 * scope que listar todas las solicitudes: solo aprobadores y administradores.
 */
@RestController
@RequestMapping("/api/auditoria")
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/read')")
    public List<EventoAuditoria> listar() {
        return auditoriaService.ultimos();
    }
}
