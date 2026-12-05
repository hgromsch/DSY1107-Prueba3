package cl.duoc.talleres360.analitica.service;

import cl.duoc.talleres360.analitica.config.AnaliticaProperties;
import cl.duoc.talleres360.analitica.model.NivelDemanda;
import org.springframework.stereotype.Component;

/**
 * Regla de negocio pura (sin Kafka ni base de datos): cómo se clasifica la
 * demanda de un taller.
 *
 *  ocupación = cupos tomados / cupos totales
 *  demanda   = (cupos tomados + solicitudes pendientes) / cupos totales
 *
 *  AGOTADO  sin cupos disponibles
 *  ALTA     ocupación o demanda >= umbral alto  (80 % por defecto)
 *  MEDIA    ocupación o demanda >= umbral medio (50 % por defecto)
 *  BAJA     el resto
 */
@Component
public class CalculadoraDemanda {

    private final AnaliticaProperties.Umbrales umbrales;

    public CalculadoraDemanda(AnaliticaProperties props) {
        this.umbrales = props.umbrales();
    }

    public static int ocupacionPct(int cuposTotales, int cuposDisponibles) {
        if (cuposTotales <= 0) {
            return 0;
        }
        int tomados = Math.max(0, cuposTotales - cuposDisponibles);
        return (int) Math.min(100, Math.round(tomados * 100.0 / cuposTotales));
    }

    public static int demandaPct(int cuposTotales, int cuposDisponibles, long pendientes) {
        if (cuposTotales <= 0) {
            return 0;
        }
        long tomados = Math.max(0, cuposTotales - cuposDisponibles);
        return (int) Math.round((tomados + Math.max(0, pendientes)) * 100.0 / cuposTotales);
    }

    public NivelDemanda clasificar(int cuposTotales, int cuposDisponibles, long pendientes) {
        if (cuposTotales > 0 && cuposDisponibles <= 0) {
            return NivelDemanda.AGOTADO;
        }
        int indicador = Math.max(ocupacionPct(cuposTotales, cuposDisponibles),
                demandaPct(cuposTotales, cuposDisponibles, pendientes));
        if (indicador >= umbrales.alta()) {
            return NivelDemanda.ALTA;
        }
        if (indicador >= umbrales.media()) {
            return NivelDemanda.MEDIA;
        }
        return NivelDemanda.BAJA;
    }
}
