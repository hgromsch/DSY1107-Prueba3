package cl.duoc.talleres360.controller;

import cl.duoc.talleres360.dto.TallerRequest;
import cl.duoc.talleres360.dto.TallerResponse;
import cl.duoc.talleres360.service.TallerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Catálogo de talleres. La lectura exige el scope "talleres/read" (lo tienen
 * solicitantes y aprobadores); crear/editar/desactivar exige "talleres/write"
 * (solo el grupo "aprobadores", ver cognito.tf y el Lambda user-token-ms).
 */
@RestController
@RequestMapping("/api/talleres")
public class TallerController {

    private final TallerService tallerService;

    public TallerController(TallerService tallerService) {
        this.tallerService = tallerService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_talleres/read')")
    public List<TallerResponse> listar() {
        return tallerService.listarActivos().stream().map(TallerResponse::desde).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_talleres/read')")
    public TallerResponse buscar(@PathVariable Long id) {
        return TallerResponse.desde(tallerService.buscarPorId(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_talleres/write')")
    public ResponseEntity<TallerResponse> crear(@Valid @RequestBody TallerRequest request) {
        TallerResponse creado = TallerResponse.desde(tallerService.crear(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_talleres/write')")
    public TallerResponse actualizar(@PathVariable Long id, @Valid @RequestBody TallerRequest request) {
        return TallerResponse.desde(tallerService.actualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_talleres/write')")
    public ResponseEntity<Void> desactivar(@PathVariable Long id) {
        tallerService.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
