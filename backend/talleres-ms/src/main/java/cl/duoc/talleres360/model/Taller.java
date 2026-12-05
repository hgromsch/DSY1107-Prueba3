package cl.duoc.talleres360.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Un taller disponible para que los usuarios soliciten participación.
 */
@Entity
@Table(name = "talleres")
public class Taller {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String nombre;

    @Column(length = 1000)
    private String descripcion;

    private String categoria;

    @Positive
    @Column(nullable = false)
    private Integer cupos;

    @Column(name = "cupos_disponibles", nullable = false)
    private Integer cuposDisponibles;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDate fechaFin;

    private String lugar;

    @Column(nullable = false)
    private boolean activo = true;

    // --- EP5: los actualiza el consumidor Kafka del tópico de ocupación ---
    /** BAJA | MEDIA | ALTA | AGOTADO, calculado por analitica-ms. */
    @Column(name = "nivel_demanda", length = 10)
    private String nivelDemanda;

    @Column(name = "ocupacion_pct")
    private Integer ocupacionPct;

    @Column(name = "demanda_actualizada_en")
    private java.time.Instant demandaActualizadaEn;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public Integer getCupos() {
        return cupos;
    }

    public void setCupos(Integer cupos) {
        this.cupos = cupos;
    }

    public Integer getCuposDisponibles() {
        return cuposDisponibles;
    }

    public void setCuposDisponibles(Integer cuposDisponibles) {
        this.cuposDisponibles = cuposDisponibles;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(LocalDate fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public LocalDate getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(LocalDate fechaFin) {
        this.fechaFin = fechaFin;
    }

    public String getLugar() {
        return lugar;
    }

    public void setLugar(String lugar) {
        this.lugar = lugar;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public String getNivelDemanda() {
        return nivelDemanda;
    }

    public void setNivelDemanda(String nivelDemanda) {
        this.nivelDemanda = nivelDemanda;
    }

    public Integer getOcupacionPct() {
        return ocupacionPct;
    }

    public void setOcupacionPct(Integer ocupacionPct) {
        this.ocupacionPct = ocupacionPct;
    }

    public java.time.Instant getDemandaActualizadaEn() {
        return demandaActualizadaEn;
    }

    public void setDemandaActualizadaEn(java.time.Instant demandaActualizadaEn) {
        this.demandaActualizadaEn = demandaActualizadaEn;
    }
}
