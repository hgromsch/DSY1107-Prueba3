package cl.duoc.talleres360.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Registro inmutable de un evento que pasó por RabbitMQ (bitácora de auditoría). */
@Entity
@Table(name = "eventos_auditoria")
public class EventoAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Único: si RabbitMQ reentrega el mismo evento no se duplica el registro. */
    @Column(name = "evento_id", nullable = false, unique = true, length = 64)
    private String eventoId;

    @Column(nullable = false, length = 60)
    private String tipo;

    @Column(length = 60)
    private String origen;

    @Column(length = 120)
    private String exchange;

    @Column(name = "routing_key", length = 120)
    private String routingKey;

    @Column(name = "ocurrido_en")
    private Instant ocurridoEn;

    @Column(name = "recibido_en", nullable = false)
    private Instant recibidoEn = Instant.now();

    @Column(length = 4000)
    private String payload;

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

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public String getExchange() {
        return exchange;
    }

    public void setExchange(String exchange) {
        this.exchange = exchange;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public void setRoutingKey(String routingKey) {
        this.routingKey = routingKey;
    }

    public Instant getOcurridoEn() {
        return ocurridoEn;
    }

    public void setOcurridoEn(Instant ocurridoEn) {
        this.ocurridoEn = ocurridoEn;
    }

    public Instant getRecibidoEn() {
        return recibidoEn;
    }

    public void setRecibidoEn(Instant recibidoEn) {
        this.recibidoEn = recibidoEn;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }
}
