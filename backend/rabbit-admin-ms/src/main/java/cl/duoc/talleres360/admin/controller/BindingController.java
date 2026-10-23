package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.dto.BindingInfo;
import cl.duoc.talleres360.admin.dto.BindingRequest;
import cl.duoc.talleres360.admin.dto.ResultadoOperacion;
import cl.duoc.talleres360.admin.service.RabbitAdminService;
import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import cl.duoc.talleres360.admin.validacion.RoutingKey;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Recurso REST "bindings". Un binding no tiene nombre propio: se identifica
 * por (exchange, cola, routingKey), por eso DELETE recibe esos tres valores.
 * <pre>
 * GET    /api/admin/bindings                                       lista bindings
 * POST   /api/admin/bindings                                       crea un binding   201
 * DELETE /api/admin/bindings?exchange=..&amp;cola=..&amp;routingKey=..     elimina un binding
 * </pre>
 */
@RestController
@RequestMapping("/api/admin/bindings")
@PreAuthorize("hasAuthority('SCOPE_mensajeria/admin')")
public class BindingController {

    private final RabbitAdminService adminService;

    public BindingController(RabbitAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public List<BindingInfo> listar() {
        return adminService.listarBindings();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResultadoOperacion crear(@Valid @RequestBody BindingRequest request) {
        return adminService.crearBinding(request);
    }

    @DeleteMapping
    public ResultadoOperacion eliminar(@RequestParam @NombreRecurso String exchange,
                                       @RequestParam @NombreRecurso String cola,
                                       @RequestParam(defaultValue = "") @RoutingKey String routingKey) {
        return adminService.eliminarBinding(new BindingRequest(exchange, cola, routingKey));
    }
}
