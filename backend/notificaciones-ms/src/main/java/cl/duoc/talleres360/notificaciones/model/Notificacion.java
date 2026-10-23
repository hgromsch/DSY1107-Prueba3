package cl.duoc.talleres360.notificaciones.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Aviso dirigido a un usuario (identificado por el "sub" de Cognito). */
@Entity
@Table(name = "notificaciones")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Evento que la originó; único para que una reentrega no duplique el aviso. */
    @Column(name = "evento_id", nullable = false, unique = true, length = 64)
    private String eventoId;

    @Column(name = "destinatario_sub", nullable = false)
    private String destinatarioSub;

    @Column(name = "destinatario_email")
    private String destinatarioEmail;

    @Column(nullable = false, length = 60)
    private String tipo;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(nullable = false, length = 1000)
    private String mensaje;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEventoId() {
        return eventoId;
    }

    public void setEventoId(String eventoId) {
        this.eventoId = eventoId;
    }

    public String getDestinatarioSub() {
        return destinatarioSub;
    }

    public void setDestinatarioSub(String destinatarioSub) {
        this.destinatarioSub = destinatarioSub;
    }

    public String getDestinatarioEmail() {
        return destinatarioEmail;
    }

    public void setDestinatarioEmail(String destinatarioEmail) {
        this.destinatarioEmail = destinatarioEmail;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(Instant creadaEn) {
        this.creadaEn = creadaEn;
    }
}
