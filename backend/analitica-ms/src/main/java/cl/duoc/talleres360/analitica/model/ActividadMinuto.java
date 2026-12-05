package cl.duoc.talleres360.analitica.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Ventana de 1 minuto (tumbling window): cuántos eventos de cada tipo ocurrieron. */
@Entity
@Table(name = "analitica_actividad_minuto")
public class ActividadMinuto {

    @Id
    private Instant minuto;

    @Column(nullable = false)
    private long creadas;
    @Column(nullable = false)
    private long aprobadas;
    @Column(nullable = false)
    private long rechazadas;
    @Column(name = "talleres_publicados", nullable = false)
    private long talleresPublicados;

    @Version
    private long version;

    protected ActividadMinuto() {
    }

    public ActividadMinuto(Instant minuto) {
        this.minuto = minuto;
    }

    public void sumar(String tipo) {
        switch (tipo) {
            case "SOLICITUD_CREADA" -> creadas++;
            case "SOLICITUD_APROBADA" -> aprobadas++;
            case "SOLICITUD_RECHAZADA" -> rechazadas++;
            case "TALLER_PUBLICADO" -> talleresPublicados++;
            default -> { }
        }
    }

    public Instant getMinuto() { return minuto; }
    public long getCreadas() { return creadas; }
    public long getAprobadas() { return aprobadas; }
    public long getRechazadas() { return rechazadas; }
    public long getTalleresPublicados() { return talleresPublicados; }
}
