package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.dto.CrearExchangeRequest;
import cl.duoc.talleres360.admin.dto.ExchangeInfo;
import cl.duoc.talleres360.admin.dto.ResultadoOperacion;
import cl.duoc.talleres360.admin.service.RabbitAdminService;
import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Recurso REST "exchanges".
 * <pre>
 * GET    /api/admin/exchanges           lista exchanges (tipo direct/topic/fanout/headers)
 * POST   /api/admin/exchanges           crea un exchange                         201
 * DELETE /api/admin/exchanges/{nombre}  elimina un exchange (409 si es protegido)
 * </pre>
 */
@RestController
@RequestMapping("/api/admin/exchanges")
@PreAuthorize("hasAuthority('SCOPE_mensajeria/admin')")
public class ExchangeController {

    private final RabbitAdminService adminService;

    public ExchangeController(RabbitAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public List<ExchangeInfo> listar() {
        return adminService.listarExchanges();
    }

    @PostMapping
    public ResponseEntity<ResultadoOperacion> crear(@Valid @RequestBody CrearExchangeRequest request) {
        ResultadoOperacion resultado = adminService.crearExchange(request);
        return ResponseEntity.created(URI.create("/api/admin/exchanges/" + request.nombre())).body(resultado);
    }

    @DeleteMapping("/{nombre}")
    public ResultadoOperacion eliminar(@PathVariable @NombreRecurso String nombre) {
        return adminService.eliminarExchange(nombre);
    }
}
