package cl.duoc.talleres360.kafkaadmin.controller;

import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.*;
import cl.duoc.talleres360.kafkaadmin.service.GrupoService;
import cl.duoc.talleres360.kafkaadmin.service.MensajeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Consumer groups y publicación de prueba (scope streaming/admin).
 *
 *   GET    /api/kafka/grupos                  estado, miembros y lag total de cada grupo
 *   GET    /api/kafka/grupos/{g}              miembros, partición asignada a cada uno, offsets y lag por partición
 *   POST   /api/kafka/grupos/{g}/offsets      reset a EARLIEST / LATEST / TIMESTAMP (grupo detenido)
 *   DELETE /api/kafka/grupos/{g}              elimina un grupo sin consumidores
 *   POST   /api/kafka/mensajes                publica mensajes de prueba
 */
@RestController
@RequestMapping("/api/kafka")
@PreAuthorize("hasAuthority('SCOPE_streaming/admin')")
public class GrupoController {

    private final GrupoService grupos;
    private final MensajeService mensajes;

    public GrupoController(GrupoService grupos, MensajeService mensajes) {
        this.grupos = grupos;
        this.mensajes = mensajes;
    }

    @GetMapping("/grupos")
    public List<GrupoResumen> listar() {
        return grupos.listar();
    }

    @GetMapping("/grupos/{grupo}")
    public GrupoDetalle detalle(@PathVariable String grupo) {
        return grupos.detalle(grupo);
    }

    @PostMapping("/grupos/{grupo}/offsets")
    public ResultadoOperacion resetear(@PathVariable String grupo, @Valid @RequestBody ResetOffsetsRequest req) {
        return grupos.resetearOffsets(grupo, req);
    }

    @DeleteMapping("/grupos/{grupo}")
    public ResultadoOperacion eliminar(@PathVariable String grupo) {
        return grupos.eliminar(grupo);
    }

    @PostMapping("/mensajes")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Publicacion> publicar(@Valid @RequestBody PublicarRequest req) {
        return mensajes.publicar(req);
    }
}
