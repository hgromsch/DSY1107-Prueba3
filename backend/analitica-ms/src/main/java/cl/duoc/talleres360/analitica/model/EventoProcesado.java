package cl.duoc.talleres360.analitica.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Registro de idempotencia y trazabilidad: cada eventoId se procesa UNA vez
 * aunque Kafka lo entregue de nuevo (entrega "al menos una vez"). Además
 * guarda de qué partición/offset vino y cuánto tardó en llegar (latencia).
 */
@Entity
@Table(name = "analitica_evento_procesado", indexes = @Index(name = "idx_evento_procesado_en", columnList = "procesado_en"))
public class EventoProcesado {

    @Id
    @Column(name = "evento_id", length = 64)
    private String eventoId;

    @Column(nullable = false, length = 40)
    private String tipo;

    @Column(name = "taller_id", nullable = false)
    private Long tallerId;

    @Column(name = "taller_nombre")
    private String tallerNombre;

    @Column(nullable = false)
    private int particion;

    @Column(name = "offset_kafka", nullable = false)
    private long offset;

    @Column(name = "ocurrido_en", nullable = false)
    private Instant ocurridoEn;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    @Column(name = "latencia_ms", nullable = false)
    private long latenciaMs;

    @Column(name = "consumidor", length = 80)
    private String consumidor;

    protected EventoProcesado() {
    }

    public EventoProcesado(String eventoId, String tipo, Long tallerId, String tallerNombre, int particion,
                           long offset, Instant ocurridoEn, Instant procesadoEn, String consumidor) {
        this.eventoId = eventoId;
        this.tipo = tipo;
        this.tallerId = tallerId;
        this.tallerNombre = tallerNombre;
        this.particion = particion;
        this.offset = offset;
        this.ocurridoEn = ocurridoEn;
        this.procesadoEn = procesadoEn;
        this.latenciaMs = Math.max(0, procesadoEn.toEpochMilli() - ocurridoEn.toEpochMilli());
        this.consumidor = consumidor;
    }

    public String getEventoId() { return eventoId; }
    public String getTipo() { return tipo; }
    public Long getTallerId() { return tallerId; }
    public String getTallerNombre() { return tallerNombre; }
    public int getParticion() { return particion; }
    public long getOffset() { return offset; }
    public Instant getOcurridoEn() { return ocurridoEn; }
    public Instant getProcesadoEn() { return procesadoEn; }
    public long getLatenciaMs() { return latenciaMs; }
    public String getConsumidor() { return consumidor; }
}
