package cl.duoc.talleres360.kafkaadmin.controller;

import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.service.MensajeService;
import cl.duoc.talleres360.kafkaadmin.service.TopicoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administración de tópicos (scope streaming/admin).
 *
 *   GET    /api/kafka/cluster                          brokers, controlador y reparto de líderes
 *   GET    /api/kafka/topicos[?internos=true]          lista con particiones, réplicas y políticas
 *   GET    /api/kafka/topicos/{t}                      particiones (líder, réplicas, ISR, offsets) y configuración
 *   POST   /api/kafka/topicos                          crea (particiones, réplicas, configuración)
 *   PUT    /api/kafka/topicos/{t}/configuracion        modifica / restablece configuración
 *   POST   /api/kafka/topicos/{t}/particiones          aumenta particiones
 *   DELETE /api/kafka/topicos/{t}                      elimina (409 si es del sistema)
 *   POST   /api/kafka/topicos/sincronizar              aplica la política declarada (idempotente)
 *   GET    /api/kafka/topicos/{t}/mensajes?limite=     últimos mensajes, sin consumer group
 */
@RestController
@Validated
@RequestMapping("/api/kafka")
@PreAuthorize("hasAuthority('SCOPE_streaming/admin')")
public class TopicoController {

    private final TopicoService topicos;
    private final MensajeService mensajes;

    public TopicoController(TopicoService topicos, MensajeService mensajes) {
        this.topicos = topicos;
        this.mensajes = mensajes;
    }

    @GetMapping("/cluster")
    public Cluster cluster() {
        return topicos.cluster();
    }

    @GetMapping("/topicos")
    public List<TopicoResumen> listar(@RequestParam(defaultValue = "false") boolean internos) {
        return topicos.listar(internos);
    }

    @GetMapping("/topicos/{nombre}")
    public TopicoDetalle detalle(@PathVariable @Pattern(regexp = PATRON_TOPICO) String nombre) {
        return topicos.detalle(nombre);
    }

    @PostMapping("/topicos")
    @ResponseStatus(HttpStatus.CREATED)
    public ResultadoOperacion crear(@Valid @RequestBody CrearTopicoRequest req) {
        return topicos.crear(req);
    }

    @PutMapping("/topicos/{nombre}/configuracion")
    public ResultadoOperacion configurar(@PathVariable @Pattern(regexp = PATRON_TOPICO) String nombre,
                                         @Valid @RequestBody ActualizarConfiguracionRequest req) {
        return topicos.actualizarConfiguracion(nombre, req);
    }

    @PostMapping("/topicos/{nombre}/particiones")
    public ResultadoOperacion particiones(@PathVariable @Pattern(regexp = PATRON_TOPICO) String nombre,
                                          @Valid @RequestBody AumentarParticionesRequest req) {
        return topicos.aumentarParticiones(nombre, req.total());
    }

    @DeleteMapping("/topicos/{nombre}")
    public ResultadoOperacion eliminar(@PathVariable @Pattern(regexp = PATRON_TOPICO) String nombre) {
        return topicos.eliminar(nombre);
    }

    @PostMapping("/topicos/sincronizar")
    public List<ResultadoOperacion> sincronizar() {
        return topicos.sincronizar();
    }

    @GetMapping("/topicos/{nombre}/mensajes")
    public List<Mensaje> mensajes(@PathVariable @Pattern(regexp = PATRON_TOPICO) String nombre,
                                  @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limite) {
        return mensajes.ultimos(nombre, limite);
    }

    private static final String PATRON_TOPICO = cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.PATRON_TOPICO;
}
