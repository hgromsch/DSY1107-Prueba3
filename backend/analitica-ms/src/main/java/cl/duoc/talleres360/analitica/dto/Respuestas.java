package cl.duoc.talleres360.analitica.dto;

import cl.duoc.talleres360.analitica.model.ActividadMinuto;
import cl.duoc.talleres360.analitica.model.EventoFallido;
import cl.duoc.talleres360.analitica.model.EventoProcesado;
import cl.duoc.talleres360.analitica.model.MetricaTaller;

import java.time.Instant;
import java.util.List;

/** DTO de salida de la API de analítica (nunca se exponen las entidades). */
public final class Respuestas {

    private Respuestas() {
    }

    public record Resumen(long talleres, long solicitudes, long pendientes, long aprobadas, long rechazadas,
                          double tasaAprobacionPct, Double tiempoResolucionPromedioSeg, double ocupacionPromedioPct,
                          long talleresDemandaAlta, long talleresAgotados, long eventosProcesados,
                          Double latenciaPromedioMs, long eventosFallidos, List<Particion> particiones,
                          Instant generadoEn) {
    }

    public record Particion(int particion, long eventos, Double latenciaPromedioMs) {
    }

    public record Taller(Long tallerId, String tallerNombre, String categoria, int cuposTotales, int cuposDisponibles,
                         long solicitudes, long pendientes, long aprobadas, long rechazadas, int ocupacionPct,
                         int demandaPct, String nivelDemanda, Double tiempoResolucionPromedioSeg,
                         Instant ultimoEventoEn) {
        public static Taller desde(MetricaTaller m) {
            return new Taller(m.getTallerId(), m.getTallerNombre(), m.getCategoria(), m.getCuposTotales(),
                    m.getCuposDisponibles(), m.getSolicitudesTotales(), m.getPendientes(), m.getAprobadas(),
                    m.getRechazadas(), m.getOcupacionPct(), m.getDemandaPct(), m.getNivelDemanda().name(),
                    m.getResoluciones() == 0 ? null : (double) m.getSegundosResolucionTotal() / m.getResoluciones(),
                    m.getUltimoEventoEn());
        }
    }

    public record Actividad(Instant minuto, long creadas, long aprobadas, long rechazadas, long talleresPublicados) {
        public static Actividad desde(ActividadMinuto a) {
            return new Actividad(a.getMinuto(), a.getCreadas(), a.getAprobadas(), a.getRechazadas(),
                    a.getTalleresPublicados());
        }

        public static Actividad vacia(Instant minuto) {
            return new Actividad(minuto, 0, 0, 0, 0);
        }
    }

    public record Evento(String eventoId, String tipo, Long tallerId, String tallerNombre, int particion, long offset,
                         Instant ocurridoEn, Instant procesadoEn, long latenciaMs, String consumidor) {
        public static Evento desde(EventoProcesado e) {
            return new Evento(e.getEventoId(), e.getTipo(), e.getTallerId(), e.getTallerNombre(), e.getParticion(),
                    e.getOffset(), e.getOcurridoEn(), e.getProcesadoEn(), e.getLatenciaMs(), e.getConsumidor());
        }
    }

    public record Fallido(Long id, String topicoDlt, String topicoOrigen, Integer particionOrigen, Long offsetOrigen,
                          String clave, String tipoError, String mensajeError, String payload, Instant recibidoEn) {
        public static Fallido desde(EventoFallido f) {
            return new Fallido(f.getId(), f.getTopicoDlt(), f.getTopicoOrigen(), f.getParticionOrigen(),
                    f.getOffsetOrigen(), f.getClave(), f.getTipoError(), f.getMensajeError(), f.getPayload(),
                    f.getRecibidoEn());
        }
    }
}
