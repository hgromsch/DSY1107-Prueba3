package cl.duoc.talleres360.analitica.controller;

import cl.duoc.talleres360.analitica.dto.Respuestas.*;
import cl.duoc.talleres360.analitica.service.ConsultaAnaliticaService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Panel de analítica en tiempo real (scope analitica/read: aprobadores y
 * administradores). Todo lo que devuelve se construyó consumiendo eventos de
 * Kafka; esta API no consulta a ningún otro microservicio.
 */
@RestController
@Validated
@RequestMapping("/api/analitica")
@PreAuthorize("hasAuthority('SCOPE_analitica/read')")
public class AnaliticaController {

    private final ConsultaAnaliticaService consulta;

    public AnaliticaController(ConsultaAnaliticaService consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/resumen")
    public Resumen resumen() {
        return consulta.resumen();
    }

    @GetMapping("/talleres")
    public List<Taller> talleres() {
        return consulta.talleres();
    }

    @GetMapping("/actividad")
    public List<Actividad> actividad(@RequestParam(defaultValue = "30") @Min(1) @Max(1440) int minutos) {
        return consulta.actividad(minutos);
    }

    @GetMapping("/eventos")
    public List<Evento> eventos(@RequestParam(defaultValue = "20") @Min(1) @Max(200) int limite) {
        return consulta.ultimosEventos(limite);
    }

    @GetMapping("/fallidos")
    public List<Fallido> fallidos(@RequestParam(defaultValue = "20") @Min(1) @Max(200) int limite) {
        return consulta.fallidos(limite);
    }
}
