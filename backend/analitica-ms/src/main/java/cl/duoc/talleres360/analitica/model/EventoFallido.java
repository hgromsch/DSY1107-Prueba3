package cl.duoc.talleres360.analitica.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Un mensaje que terminó en un Dead Letter Topic, con la causa, para revisarlo desde el front. */
@Entity
@Table(name = "analitica_evento_fallido")
public class EventoFallido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "topico_dlt", nullable = false)
    private String topicoDlt;

    @Column(name = "topico_origen")
    private String topicoOrigen;

    @Column(name = "particion_origen")
    private Integer particionOrigen;

    @Column(name = "offset_origen")
    private Long offsetOrigen;

    @Column(length = 120)
    private String clave;

    @Column(name = "tipo_error", length = 255)
    private String tipoError;

    @Column(name = "mensaje_error", length = 1000)
    private String mensajeError;

    @Column(length = 2000)
    private String payload;

    @Column(name = "recibido_en", nullable = false)
    private Instant recibidoEn = Instant.now();

    protected EventoFallido() {
    }

    public EventoFallido(String topicoDlt, String topicoOrigen, Integer particionOrigen, Long offsetOrigen,
                         String clave, String tipoError, String mensajeError, String payload) {
        this.topicoDlt = topicoDlt;
        this.topicoOrigen = topicoOrigen;
        this.particionOrigen = particionOrigen;
        this.offsetOrigen = offsetOrigen;
        this.clave = recortar(clave, 120);
        this.tipoError = recortar(tipoError, 255);
        this.mensajeError = recortar(mensajeError, 1000);
        this.payload = recortar(payload, 2000);
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public Long getId() { return id; }
    public String getTopicoDlt() { return topicoDlt; }
    public String getTopicoOrigen() { return topicoOrigen; }
    public Integer getParticionOrigen() { return particionOrigen; }
    public Long getOffsetOrigen() { return offsetOrigen; }
    public String getClave() { return clave; }
    public String getTipoError() { return tipoError; }
    public String getMensajeError() { return mensajeError; }
    public String getPayload() { return payload; }
    public Instant getRecibidoEn() { return recibidoEn; }
}
