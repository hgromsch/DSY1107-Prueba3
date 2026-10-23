package cl.duoc.talleres360.notificaciones.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Comprobante (ticket) de inscripción a un taller, emitido al aprobarse la solicitud. */
@Entity
@Table(name = "comprobantes")
public class Comprobante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String codigo;

    /** Una solicitud aprobada tiene a lo más un comprobante (idempotencia). */
    @Column(name = "solicitud_id", nullable = false, unique = true)
    private Long solicitudId;

    @Column(name = "taller_id")
    private Long tallerId;

    @Column(name = "taller_nombre")
    private String tallerNombre;

    @Column(name = "solicitante_sub", nullable = false)
    private String solicitanteSub;

    @Column(name = "solicitante_email")
    private String solicitanteEmail;

    @Column(name = "aprobador_email")
    private String aprobadorEmail;

    @Column(name = "emitido_en", nullable = false)
    private Instant emitidoEn = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public Long getSolicitudId() {
        return solicitudId;
    }

    public void setSolicitudId(Long solicitudId) {
        this.solicitudId = solicitudId;
    }

    public Long getTallerId() {
        return tallerId;
    }

    public void setTallerId(Long tallerId) {
        this.tallerId = tallerId;
    }

    public String getTallerNombre() {
        return tallerNombre;
    }

    public void setTallerNombre(String tallerNombre) {
        this.tallerNombre = tallerNombre;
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

    public String getAprobadorEmail() {
        return aprobadorEmail;
    }

    public void setAprobadorEmail(String aprobadorEmail) {
        this.aprobadorEmail = aprobadorEmail;
    }

    public Instant getEmitidoEn() {
        return emitidoEn;
    }

    public void setEmitidoEn(Instant emitidoEn) {
        this.emitidoEn = emitidoEn;
    }
}
