package cl.duoc.talleres360.controller;

import cl.duoc.talleres360.dto.ResolucionRequest;
import cl.duoc.talleres360.dto.SolicitudRequest;
import cl.duoc.talleres360.dto.SolicitudResponse;
import cl.duoc.talleres360.security.UsuarioAutenticado;
import cl.duoc.talleres360.service.SolicitudService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Solicitudes de participación en talleres. "solicitudes/create" lo tiene el
 * grupo "solicitantes"; "solicitudes/read" y "solicitudes/approve" solo el
 * grupo "aprobadores" (mapeo en el trigger Pre Token Generation de Cognito).
 */
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudController {

    private final SolicitudService solicitudService;

    public SolicitudController(SolicitudService solicitudService) {
        this.solicitudService = solicitudService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/create')")
    public ResponseEntity<SolicitudResponse> solicitar(@Valid @RequestBody SolicitudRequest request,
                                                         JwtAuthenticationToken auth) {
        var solicitud = solicitudService.solicitar(
                request.tallerId(), UsuarioAutenticado.sub(auth), UsuarioAutenticado.email(auth));
        return ResponseEntity.status(HttpStatus.CREATED).body(SolicitudResponse.desde(solicitud));
    }

    @GetMapping("/mias")
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/create')")
    public List<SolicitudResponse> misSolicitudes(JwtAuthenticationToken auth) {
        return solicitudService.listarMias(UsuarioAutenticado.sub(auth)).stream()
                .map(SolicitudResponse::desde).toList();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/read')")
    public List<SolicitudResponse> listarTodas(@RequestParam(required = false, defaultValue = "false") boolean soloPendientes) {
        var solicitudes = soloPendientes ? solicitudService.listarPendientes() : solicitudService.listarTodas();
        return solicitudes.stream().map(SolicitudResponse::desde).toList();
    }

    @PatchMapping("/{id}/aprobar")
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/approve')")
    public SolicitudResponse aprobar(@PathVariable Long id, @RequestBody(required = false) ResolucionRequest body,
                                      JwtAuthenticationToken auth) {
        String comentario = body != null ? body.comentario() : null;
        var solicitud = solicitudService.aprobar(id, UsuarioAutenticado.sub(auth), UsuarioAutenticado.email(auth), comentario);
        return SolicitudResponse.desde(solicitud);
    }

    @PatchMapping("/{id}/rechazar")
    @PreAuthorize("hasAuthority('SCOPE_solicitudes/approve')")
    public SolicitudResponse rechazar(@PathVariable Long id, @RequestBody(required = false) ResolucionRequest body,
                                       JwtAuthenticationToken auth) {
        String comentario = body != null ? body.comentario() : null;
        var solicitud = solicitudService.rechazar(id, UsuarioAutenticado.sub(auth), UsuarioAutenticado.email(auth), comentario);
        return SolicitudResponse.desde(solicitud);
    }
}
