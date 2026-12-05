package cl.duoc.talleres360.analitica.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Proyección (read model) de un taller construida SOLO a partir del stream de
 * eventos: analitica-ms nunca consulta la base de talleres-ms.
 */
@Entity
@Table(name = "analitica_metrica_taller")
public class MetricaTaller {

    @Id
    @Column(name = "taller_id")
    private Long tallerId;

    @Column(name = "taller_nombre", nullable = false)
    private String tallerNombre;

    private String categoria;

    @Column(name = "cupos_totales", nullable = false)
    private int cuposTotales;

    @Column(name = "cupos_disponibles", nullable = false)
    private int cuposDisponibles;

    @Column(name = "solicitudes_totales", nullable = false)
    private long solicitudesTotales;

    @Column(nullable = false)
    private long pendientes;

    @Column(nullable = false)
    private long aprobadas;

    @Column(nullable = false)
    private long rechazadas;

    @Column(name = "ocupacion_pct", nullable = false)
    private int ocupacionPct;

    @Column(name = "demanda_pct", nullable = false)
    private int demandaPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_demanda", nullable = false, length = 10)
    private NivelDemanda nivelDemanda = NivelDemanda.BAJA;

    /** Suma de segundos entre solicitud y resolución, para el promedio. */
    @Column(name = "segundos_resolucion_total", nullable = false)
    private long segundosResolucionTotal;

    @Column(nullable = false)
    private long resoluciones;

    @Column(name = "ultimo_evento_en")
    private Instant ultimoEventoEn;

    @Version
    private long version;

    protected MetricaTaller() {
    }

    public MetricaTaller(Long tallerId, String tallerNombre) {
        this.tallerId = tallerId;
        this.tallerNombre = tallerNombre;
    }

    public Long getTallerId() { return tallerId; }
    public String getTallerNombre() { return tallerNombre; }
    public void setTallerNombre(String tallerNombre) { this.tallerNombre = tallerNombre; }
    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public int getCuposTotales() { return cuposTotales; }
    public void setCuposTotales(int cuposTotales) { this.cuposTotales = cuposTotales; }
    public int getCuposDisponibles() { return cuposDisponibles; }
    public void setCuposDisponibles(int cuposDisponibles) { this.cuposDisponibles = cuposDisponibles; }
    public long getSolicitudesTotales() { return solicitudesTotales; }
    public void setSolicitudesTotales(long solicitudesTotales) { this.solicitudesTotales = solicitudesTotales; }
    public long getPendientes() { return pendientes; }
    public void setPendientes(long pendientes) { this.pendientes = pendientes; }
    public long getAprobadas() { return aprobadas; }
    public void setAprobadas(long aprobadas) { this.aprobadas = aprobadas; }
    public long getRechazadas() { return rechazadas; }
    public void setRechazadas(long rechazadas) { this.rechazadas = rechazadas; }
    public int getOcupacionPct() { return ocupacionPct; }
    public void setOcupacionPct(int ocupacionPct) { this.ocupacionPct = ocupacionPct; }
    public int getDemandaPct() { return demandaPct; }
    public void setDemandaPct(int demandaPct) { this.demandaPct = demandaPct; }
    public NivelDemanda getNivelDemanda() { return nivelDemanda; }
    public void setNivelDemanda(NivelDemanda nivelDemanda) { this.nivelDemanda = nivelDemanda; }
    public long getSegundosResolucionTotal() { return segundosResolucionTotal; }
    public void setSegundosResolucionTotal(long segundosResolucionTotal) { this.segundosResolucionTotal = segundosResolucionTotal; }
    public long getResoluciones() { return resoluciones; }
    public void setResoluciones(long resoluciones) { this.resoluciones = resoluciones; }
    public Instant getUltimoEventoEn() { return ultimoEventoEn; }
    public void setUltimoEventoEn(Instant ultimoEventoEn) { this.ultimoEventoEn = ultimoEventoEn; }
}
