package cl.duoc.talleres360.kafkaadmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Contratos de entrada y salida de la API de administración de Kafka. */
public final class KafkaDtos {

    private KafkaDtos() {
    }

    /** Nombres válidos de tópico en Kafka: letras, números, punto, guion y guion bajo. */
    public static final String PATRON_TOPICO = "[a-zA-Z0-9._-]{1,200}";

    // ----------------------------- Clúster -----------------------------
    public record Broker(int id, String host, int port, String rack, boolean controlador,
                         int particionesLider, int replicas) {
    }

    public record Cluster(String clusterId, int controladorId, List<Broker> brokers, int topicos,
                          int particiones, int particionesSubReplicadas, int particionesSinLider) {
    }

    // ----------------------------- Tópicos -----------------------------
    public record TopicoResumen(String nombre, int particiones, int replicas, String cleanupPolicy,
                                String retentionMs, String minInsyncReplicas, long mensajesRetenidos,
                                int particionesSubReplicadas, boolean protegido) {
    }

    public record Particion(int id, Integer lider, List<Integer> replicas, List<Integer> isr,
                            long offsetInicio, long offsetFin, boolean subReplicada) {
    }

    public record Configuracion(String clave, String valor, String origen, boolean editable) {
    }

    public record TopicoDetalle(String nombre, boolean interno, boolean protegido, int replicas,
                                List<Particion> particiones, List<Configuracion> configuracion) {
    }

    public record CrearTopicoRequest(
            @NotBlank @Pattern(regexp = PATRON_TOPICO, message = "solo letras, números, '.', '-' y '_'") String nombre,
            @Min(1) @Max(30) int particiones,
            @Min(1) @Max(3) short replicas,
            Map<@NotBlank String, @NotBlank String> configuracion) {
    }

    /** {@code establecer}: claves a fijar; {@code restablecer}: claves que vuelven al valor por defecto del broker. */
    public record ActualizarConfiguracionRequest(Map<@NotBlank String, @NotBlank String> establecer,
                                                 List<@NotBlank String> restablecer) {
    }

    public record AumentarParticionesRequest(@Min(1) @Max(60) int total) {
    }

    // ------------------------- Consumer groups -------------------------
    public record GrupoResumen(String grupo, String estado, int miembros, Integer coordinador,
                               List<String> topicos, long lagTotal) {
    }

    public record Miembro(String consumidorId, String clientId, String host, List<String> particiones) {
    }

    public record OffsetParticion(String topico, int particion, Long offsetConfirmado, long offsetFin, long lag,
                                  String consumidor) {
    }

    public record GrupoDetalle(String grupo, String estado, String estrategiaAsignacion, Integer coordinador,
                               List<Miembro> miembros, List<OffsetParticion> offsets, long lagTotal) {
    }

    public enum EstrategiaReset { EARLIEST, LATEST, TIMESTAMP }

    public record ResetOffsetsRequest(@NotBlank @Pattern(regexp = PATRON_TOPICO) String topico,
                                      @NotNull EstrategiaReset estrategia,
                                      Instant timestamp) {
    }

    // ----------------------------- Mensajes ----------------------------
    public record Mensaje(int particion, long offset, Instant timestamp, String clave, String valor,
                          Map<String, String> headers) {
    }

    public record PublicarRequest(@NotBlank @Pattern(regexp = PATRON_TOPICO) String topico,
                                  @Size(max = 200) String clave,
                                  @NotBlank @Size(max = 100_000) String valor,
                                  @Min(1) @Max(500) Integer cantidad) {
    }

    public record Publicacion(String topico, int particion, long offset, String clave) {
    }

    // ----------------------------- Genérico ----------------------------
    public record ResultadoOperacion(String operacion, String recurso, List<String> detalle) {
    }
}
