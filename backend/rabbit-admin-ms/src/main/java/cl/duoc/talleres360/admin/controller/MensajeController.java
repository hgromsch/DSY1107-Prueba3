package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.dto.PublicacionResultado;
import cl.duoc.talleres360.admin.dto.PublicarMensajeRequest;
import cl.duoc.talleres360.admin.productor.PublicadorMensajesPrueba;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** POST /api/admin/messages — publica un mensaje de prueba (202 Accepted: se procesa de forma asíncrona). */
@RestController
@RequestMapping("/api/admin/messages")
@PreAuthorize("hasAuthority('SCOPE_mensajeria/admin')")
public class MensajeController {

    private final PublicadorMensajesPrueba publicador;

    public MensajeController(PublicadorMensajesPrueba publicador) {
        this.publicador = publicador;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PublicacionResultado publicar(@Valid @RequestBody PublicarMensajeRequest request) {
        return publicador.publicar(request);
    }
}
