package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.dto.ColaInfo;
import cl.duoc.talleres360.admin.dto.CrearColaRequest;
import cl.duoc.talleres360.admin.dto.ResultadoOperacion;
import cl.duoc.talleres360.admin.service.RabbitAdminService;
import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Recurso REST "colas".
 * <pre>
 * GET    /api/admin/queues                    lista colas (mensajes, consumidores, nodo líder, réplicas)
 * GET    /api/admin/queues/{nombre}           detalle de una cola
 * POST   /api/admin/queues                    crea una cola (opcionalmente con su DLQ)      201
 * DELETE /api/admin/queues/{nombre}           elimina (?soloSiVacia=true exige que esté vacía)
 * POST   /api/admin/queues/{nombre}/purge     vacía la cola
 * POST   /api/admin/queues/{nombre}/reprocess devuelve los mensajes de una DLQ a su origen
 * </pre>
 */
@RestController
@RequestMapping("/api/admin/queues")
@PreAuthorize("hasAuthority('SCOPE_mensajeria/admin')")
public class ColaController {

    private final RabbitAdminService adminService;

    public ColaController(RabbitAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public List<ColaInfo> listar() {
        return adminService.listarColas();
    }

    @GetMapping("/{nombre}")
    public ColaInfo obtener(@PathVariable @NombreRecurso String nombre) {
        return adminService.obtenerCola(nombre);
    }

    @PostMapping
    public ResponseEntity<ResultadoOperacion> crear(@Valid @RequestBody CrearColaRequest request) {
        ResultadoOperacion resultado = adminService.crearCola(request);
        return ResponseEntity.created(URI.create("/api/admin/queues/" + request.nombre())).body(resultado);
    }

    @DeleteMapping("/{nombre}")
    public ResultadoOperacion eliminar(@PathVariable @NombreRecurso String nombre,
                                       @RequestParam(defaultValue = "false") boolean soloSiVacia) {
        return adminService.eliminarCola(nombre, soloSiVacia);
    }

    @PostMapping("/{nombre}/purge")
    public ResultadoOperacion purgar(@PathVariable @NombreRecurso String nombre) {
        return adminService.purgarCola(nombre);
    }

    @PostMapping("/{nombre}/reprocess")
    @ResponseStatus(HttpStatus.OK)
    public ResultadoOperacion reprocesar(@PathVariable @NombreRecurso String nombre) {
        return adminService.reprocesarDlq(nombre);
    }
}
