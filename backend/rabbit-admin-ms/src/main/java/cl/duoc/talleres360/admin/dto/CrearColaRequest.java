package cl.duoc.talleres360.admin.dto;

import cl.duoc.talleres360.admin.validacion.NombreRecurso;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * POST /api/admin/queues. Si {@code conDlq} es true, el servicio crea además
 * la cola "&lt;nombre&gt;.dlq" y la enlaza al dead-letter exchange indicado.
 */
public record CrearColaRequest(
        @NombreRecurso String nombre,
        @NotNull TipoCola tipo,
        Boolean durable,
        @Positive @Max(2_592_000_000L) Long ttlMs,
        @Positive @Max(10_000_000) Integer maxLength,
        @Positive @Max(100) Integer maxEntregas,
        boolean conDlq,
        @Size(max = 255) String deadLetterExchange
) {

    public boolean esDurable() {
        return durable == null || durable;
    }

    @JsonIgnore
    @AssertTrue(message = "una cola QUORUM siempre es durable: no se puede crear con durable=false")
    public boolean isQuorumDurable() {
        return tipo != TipoCola.QUORUM || esDurable();
    }

    @JsonIgnore
    @AssertTrue(message = "maxEntregas (x-delivery-limit) solo aplica a colas QUORUM")
    public boolean isMaxEntregasSoloQuorum() {
        return maxEntregas == null || tipo == TipoCola.QUORUM;
    }

    @JsonIgnore
    @AssertTrue(message = "conDlq=true requiere deadLetterExchange")
    public boolean isDlqConExchange() {
        return !conDlq || (deadLetterExchange != null && !deadLetterExchange.isBlank());
    }

    @JsonIgnore
    @AssertTrue(message = "el nombre no puede terminar en .dlq si conDlq=true (la DLQ se crea sola)")
    public boolean isNombreNoEsDlq() {
        return !conDlq || nombre == null || !nombre.endsWith(".dlq");
    }
}
