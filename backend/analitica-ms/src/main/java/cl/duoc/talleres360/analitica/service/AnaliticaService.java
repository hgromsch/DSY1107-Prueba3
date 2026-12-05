package cl.duoc.talleres360.analitica.service;

import cl.duoc.talleres360.analitica.model.ActividadMinuto;
import cl.duoc.talleres360.analitica.model.EventoProcesado;
import cl.duoc.talleres360.analitica.model.MetricaTaller;
import cl.duoc.talleres360.analitica.model.NivelDemanda;
import cl.duoc.talleres360.analitica.repository.ActividadMinutoRepository;
import cl.duoc.talleres360.analitica.repository.EventoProcesadoRepository;
import cl.duoc.talleres360.analitica.repository.MetricaTallerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Lógica de dominio de la analítica. No sabe que existe Kafka: recibe un
 * {@link HechoSolicitud} (traducido por el consumidor) y devuelve el nuevo
 * {@link EstadoOcupacion} del taller, que la capa de mensajería publica.
 */
@Service
public class AnaliticaService {

    private static final Logger log = LoggerFactory.getLogger(AnaliticaService.class);

    private final MetricaTallerRepository metricas;
    private final ActividadMinutoRepository actividad;
    private final EventoProcesadoRepository procesados;
    private final CalculadoraDemanda calculadora;
    private final Clock reloj;

    public AnaliticaService(MetricaTallerRepository metricas, ActividadMinutoRepository actividad,
                            EventoProcesadoRepository procesados, CalculadoraDemanda calculadora, Clock reloj) {
        this.metricas = metricas;
        this.actividad = actividad;
        this.procesados = procesados;
        this.calculadora = calculadora;
        this.reloj = reloj;
    }

    /** Un hecho de negocio ya validado, con su origen en el log (partición/offset). */
    public record HechoSolicitud(String eventoId, String tipo, Instant ocurridoEn, Long tallerId, String tallerNombre,
                                 String categoria, int cuposTotales, int cuposDisponibles, Instant fechaSolicitud,
                                 int particion, long offset, String consumidor) {
    }

    /** Estado del taller tras aplicar el hecho. {@code duplicado}: el evento ya se había procesado antes. */
    public record EstadoOcupacion(String eventoOrigenId, Long tallerId, String tallerNombre, int cuposTotales,
                                  int cuposDisponibles, long pendientes, int ocupacionPct, int demandaPct,
                                  NivelDemanda nivel, NivelDemanda nivelAnterior, Instant calculadoEn,
                                  boolean duplicado) {
        public boolean cambioDeNivel() {
            return nivel != nivelAnterior;
        }
    }

    @Transactional
    public EstadoOcupacion procesar(HechoSolicitud hecho) {
        if (procesados.existsById(hecho.eventoId())) {
            // Reentrega (reintento o rebalanceo): no se vuelve a contar. Se
            // devuelve el estado vigente para que se republique (idempotente:
            // mismo id, misma clave en un tópico compactado).
            log.info("[ANALITICA] evento {} ya procesado: se ignora el duplicado", hecho.eventoId());
            MetricaTaller m = metricas.findById(hecho.tallerId()).orElseGet(() -> nueva(hecho));
            return estado(hecho.eventoId(), m, m.getNivelDemanda(), true);
        }

        MetricaTaller m = metricas.findById(hecho.tallerId()).orElseGet(() -> nueva(hecho));
        NivelDemanda anterior = m.getNivelDemanda();
        m.setTallerNombre(hecho.tallerNombre());
        m.setCategoria(hecho.categoria());
        // La foto de cupos viene en el evento: es la verdad del momento del hecho.
        m.setCuposTotales(hecho.cuposTotales());
        m.setCuposDisponibles(hecho.cuposDisponibles());

        switch (hecho.tipo()) {
            case "SOLICITUD_CREADA" -> {
                m.setSolicitudesTotales(m.getSolicitudesTotales() + 1);
                m.setPendientes(m.getPendientes() + 1);
            }
            case "SOLICITUD_APROBADA" -> {
                m.setPendientes(Math.max(0, m.getPendientes() - 1));
                m.setAprobadas(m.getAprobadas() + 1);
                sumarResolucion(m, hecho);
            }
            case "SOLICITUD_RECHAZADA" -> {
                m.setPendientes(Math.max(0, m.getPendientes() - 1));
                m.setRechazadas(m.getRechazadas() + 1);
                sumarResolucion(m, hecho);
            }
            default -> { // TALLER_PUBLICADO: solo actualiza la foto del taller
            }
        }
        m.setOcupacionPct(CalculadoraDemanda.ocupacionPct(m.getCuposTotales(), m.getCuposDisponibles()));
        m.setDemandaPct(CalculadoraDemanda.demandaPct(m.getCuposTotales(), m.getCuposDisponibles(), m.getPendientes()));
        m.setNivelDemanda(calculadora.clasificar(m.getCuposTotales(), m.getCuposDisponibles(), m.getPendientes()));
        m.setUltimoEventoEn(hecho.ocurridoEn());
        metricas.save(m);

        Instant minuto = hecho.ocurridoEn().truncatedTo(ChronoUnit.MINUTES);
        ActividadMinuto ventana = actividad.findById(minuto).orElseGet(() -> new ActividadMinuto(minuto));
        ventana.sumar(hecho.tipo());
        actividad.save(ventana);

        procesados.save(new EventoProcesado(hecho.eventoId(), hecho.tipo(), hecho.tallerId(), hecho.tallerNombre(),
                hecho.particion(), hecho.offset(), hecho.ocurridoEn(), Instant.now(reloj), hecho.consumidor()));

        if (m.getNivelDemanda() != anterior) {
            log.info("[ANALITICA] taller {} '{}' cambia de demanda {} -> {} (ocupación {}%, demanda {}%)",
                    m.getTallerId(), m.getTallerNombre(), anterior, m.getNivelDemanda(), m.getOcupacionPct(), m.getDemandaPct());
        }
        return estado(hecho.eventoId(), m, anterior, false);
    }

    private MetricaTaller nueva(HechoSolicitud hecho) {
        return new MetricaTaller(hecho.tallerId(), hecho.tallerNombre());
    }

    private void sumarResolucion(MetricaTaller m, HechoSolicitud hecho) {
        if (hecho.fechaSolicitud() != null && !hecho.ocurridoEn().isBefore(hecho.fechaSolicitud())) {
            m.setSegundosResolucionTotal(m.getSegundosResolucionTotal()
                    + Duration.between(hecho.fechaSolicitud(), hecho.ocurridoEn()).toSeconds());
            m.setResoluciones(m.getResoluciones() + 1);
        }
    }

    private EstadoOcupacion estado(String eventoOrigenId, MetricaTaller m, NivelDemanda anterior, boolean duplicado) {
        return new EstadoOcupacion(eventoOrigenId, m.getTallerId(), m.getTallerNombre(), m.getCuposTotales(),
                m.getCuposDisponibles(), m.getPendientes(), m.getOcupacionPct(), m.getDemandaPct(),
                m.getNivelDemanda(), anterior, Instant.now(reloj), duplicado);
    }
}
