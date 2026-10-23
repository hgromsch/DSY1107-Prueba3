package cl.duoc.talleres360.notificaciones.mensajeria.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Espejo tipado del bloque "mensajeria:" de application.yml (única fuente de nombres). */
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
            @NotBlank String comprobanteEmitido,
            @NotBlank String noEnrutable
    ) {
    }

    public record Colas(
            @Valid @NotNull ColaConDlq notificaciones,
            @Valid @NotNull ColaConDlq comprobantes,
            @Valid @NotNull ColaSimple noEnrutables
    ) {
    }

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
