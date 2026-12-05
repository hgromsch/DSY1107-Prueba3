package cl.duoc.talleres360.analitica.service;

import cl.duoc.talleres360.analitica.dto.Respuestas.*;
import cl.duoc.talleres360.analitica.model.MetricaTaller;
import cl.duoc.talleres360.analitica.model.NivelDemanda;
import cl.duoc.talleres360.analitica.repository.ActividadMinutoRepository;
import cl.duoc.talleres360.analitica.repository.EventoFallidoRepository;
import cl.duoc.talleres360.analitica.repository.EventoProcesadoRepository;
import cl.duoc.talleres360.analitica.repository.MetricaTallerRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Lecturas para el panel en tiempo real del front. */
@Service
@Transactional(readOnly = true)
public class ConsultaAnaliticaService {

    private final MetricaTallerRepository metricas;
    private final ActividadMinutoRepository actividad;
    private final EventoProcesadoRepository procesados;
    private final EventoFallidoRepository fallidos;
    private final Clock reloj;

    public ConsultaAnaliticaService(MetricaTallerRepository metricas, ActividadMinutoRepository actividad,
                                    EventoProcesadoRepository procesados, EventoFallidoRepository fallidos,
                                    Clock reloj) {
        this.metricas = metricas;
        this.actividad = actividad;
        this.procesados = procesados;
        this.fallidos = fallidos;
        this.reloj = reloj;
    }

    public Resumen resumen() {
        List<MetricaTaller> todas = metricas.findAll();
        long solicitudes = todas.stream().mapToLong(MetricaTaller::getSolicitudesTotales).sum();
        long pendientes = todas.stream().mapToLong(MetricaTaller::getPendientes).sum();
        long aprobadas = todas.stream().mapToLong(MetricaTaller::getAprobadas).sum();
        long rechazadas = todas.stream().mapToLong(MetricaTaller::getRechazadas).sum();
        long resoluciones = todas.stream().mapToLong(MetricaTaller::getResoluciones).sum();
        long segundos = todas.stream().mapToLong(MetricaTaller::getSegundosResolucionTotal).sum();
        double ocupacion = todas.stream().mapToInt(MetricaTaller::getOcupacionPct).average().orElse(0);
        long altas = todas.stream().filter(m -> m.getNivelDemanda() == NivelDemanda.ALTA).count();
        long agotados = todas.stream().filter(m -> m.getNivelDemanda() == NivelDemanda.AGOTADO).count();
        List<Particion> particiones = procesados.resumenPorParticion().stream()
                .map(p -> new Particion(p.getParticion(), p.getEventos(), redondear(p.getLatenciaPromedioMs())))
                .toList();
        return new Resumen(todas.size(), solicitudes, pendientes, aprobadas, rechazadas,
                aprobadas + rechazadas == 0 ? 0 : redondear(aprobadas * 100.0 / (aprobadas + rechazadas)),
                resoluciones == 0 ? null : redondear((double) segundos / resoluciones),
                redondear(ocupacion), altas, agotados, procesados.count(),
                redondear(procesados.latenciaPromedioMs()), fallidos.count(), particiones, Instant.now(reloj));
    }

    public List<Taller> talleres() {
        return metricas.findAllByOrderByDemandaPctDescTallerNombreAsc().stream().map(Taller::desde).toList();
    }

    /** Serie de los últimos N minutos, rellenando con ceros los minutos sin eventos. */
    public List<Actividad> actividad(int minutos) {
        Instant hasta = Instant.now(reloj).truncatedTo(ChronoUnit.MINUTES);
        Instant desde = hasta.minus(minutos - 1L, ChronoUnit.MINUTES);
        Map<Instant, Actividad> conDatos = actividad.findByMinutoGreaterThanEqualOrderByMinutoAsc(desde).stream()
                .map(Actividad::desde)
                .collect(Collectors.toMap(Actividad::minuto, Function.identity()));
        List<Actividad> serie = new ArrayList<>(minutos);
        for (Instant m = desde; !m.isAfter(hasta); m = m.plus(1, ChronoUnit.MINUTES)) {
            serie.add(conDatos.getOrDefault(m, Actividad.vacia(m)));
        }
        return serie;
    }

    public List<Evento> ultimosEventos(int limite) {
        return procesados.findAllByOrderByProcesadoEnDesc(PageRequest.of(0, limite)).stream().map(Evento::desde).toList();
    }

    public List<Fallido> fallidos(int limite) {
        return fallidos.findAllByOrderByRecibidoEnDesc(PageRequest.of(0, limite)).stream().map(Fallido::desde).toList();
    }

    private static Double redondear(Double valor) {
        return valor == null ? null : Math.round(valor * 10.0) / 10.0;
    }
}
