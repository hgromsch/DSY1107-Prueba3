package cl.duoc.talleres360.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Solicitud de un usuario (identificado por el "sub" del JWT de Cognito) para
 * participar en un {@link Taller}. Un aprobador (grupo "aprobadores") la
 * aprueba o rechaza; el backend nunca recibe la contraseña ni gestiona
 * sesiones, solo confía en el JWT validado por el filtro de seguridad.
 */
@Entity
@Table(name = "solicitudes_participacion")
public class SolicitudParticipacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "taller_id", nullable = false)
    private Taller taller;

    @Column(name = "solicitante_sub", nullable = false)
    private String solicitanteSub;

    @Column(name = "solicitante_email", nullable = false)
    private String solicitanteEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoSolicitud estado = EstadoSolicitud.PENDIENTE;

    @Column(name = "fecha_solicitud", nullable = false)
    private Instant fechaSolicitud = Instant.now();

    @Column(name = "fecha_resolucion")
    private Instant fechaResolucion;

    @Column(name = "aprobador_sub")
    private String aprobadorSub;

    @Column(name = "aprobador_email")
    private String aprobadorEmail;

    @Column(length = 500)
    private String comentario;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Taller getTaller() {
        return taller;
    }

    public void setTaller(Taller taller) {
        this.taller = taller;
    }

    public String getSolicitanteSub() {
        return solicitanteSub;
    }

    public void setSolicitanteSub(String solicitanteSub) {
        this.solicitanteSub = solicitanteSub;
    }

    public String getSolicitanteEmail() {
        return solicitanteEmail;
    }

    public void setSolicitanteEmail(String solicitanteEmail) {
        this.solicitanteEmail = solicitanteEmail;
    }

    public EstadoSolicitud getEstado() {
        return estado;
    }

    public void setEstado(EstadoSolicitud estado) {
        this.estado = estado;
    }

    public Instant getFechaSolicitud() {
        return fechaSolicitud;
    }

    public void setFechaSolicitud(Instant fechaSolicitud) {
        this.fechaSolicitud = fechaSolicitud;
    }

    public Instant getFechaResolucion() {
        return fechaResolucion;
    }

    public void setFechaResolucion(Instant fechaResolucion) {
        this.fechaResolucion = fechaResolucion;
    }

    public String getAprobadorSub() {
        return aprobadorSub;
    }

    public void setAprobadorSub(String aprobadorSub) {
        this.aprobadorSub = aprobadorSub;
    }

    public String getAprobadorEmail() {
        return aprobadorEmail;
    }

    public void setAprobadorEmail(String aprobadorEmail) {
        this.aprobadorEmail = aprobadorEmail;
    }

    public String getComentario() {
        return comentario;
    }

    public void setComentario(String comentario) {
        this.comentario = comentario;
    }
}

