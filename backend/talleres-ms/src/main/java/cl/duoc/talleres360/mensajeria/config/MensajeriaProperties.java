package cl.duoc.talleres360.mensajeria.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Espejo tipado del bloque "mensajeria:" de application.yml. Es la única
 * fuente de nombres de exchanges, colas y routing keys del microservicio:
 * si un nombre falta o queda vacío, la aplicación no arranca.
 */
@Validated
@ConfigurationProperties(prefix = "mensajeria")
public record MensajeriaProperties(
        @Valid @NotNull Exchanges exchanges,
        @Valid @NotNull RoutingKeys routingKeys,
        @Valid @NotNull Colas colas,
        @Valid @NotNull Politica politica
) {

    public record Exchanges(
            @NotBlank String eventos,
            @NotBlank String documentos,
            @NotBlank String deadLetter
    ) {
    }

    public record RoutingKeys(
            @NotBlank String solicitudCreada,
            @NotBlank String solicitudAprobada,
            @NotBlank String solicitudRechazada,
            @NotBlank String tallerPublicado,
            @NotBlank String comprobanteInscripcion,
            @NotBlank String noEnrutable
    ) {
    }

    public record Colas(
            @Valid @NotNull ColaConDlq auditoria,
            @Valid @NotNull ColaSimple noEnrutables
    ) {
    }

    /** Cola de trabajo + su DLQ: "patron" es la binding key contra el exchange de origen. */
    public record ColaConDlq(
            @NotBlank String nombre,
            @NotBlank String patron,
            @NotBlank String dlq,
            @NotBlank String dlqRoutingKey
    ) {
    }

    public record ColaSimple(@NotBlank String nombre) {
    }

    public record Politica(
            @Positive int maxEntregas,
            @Positive long dlqTtlMs,
            @Positive int dlqMaxLength
    ) {
    }
}
