package cl.duoc.talleres360.admin.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/** Espejo tipado del bloque "mensajeria:" de application.yml del administrador. */
@Validated
@ConfigurationProperties(prefix = "mensajeria")
public record MensajeriaProperties(
        @Valid @NotNull Management management,
        @Valid @NotNull Exchanges exchanges,
        @Valid @NotNull RoutingKeys routingKeys,
        @Valid @NotNull Colas colas,
        @NotNull List<String> recursosProtegidos,
        @Valid @NotNull Politica politica
) {

    public record Management(@NotBlank String url, @NotBlank String username, @NotBlank String password) {
    }

    public record Exchanges(@NotBlank String deadLetter) {
    }

    public record RoutingKeys(@NotBlank String noEnrutable) {
    }

    public record Colas(@Valid @NotNull ColaSimple noEnrutables) {
    }

    public record ColaSimple(@NotBlank String nombre) {
    }

    public record Politica(@Positive int maxMensajesReproceso, @Positive long dlqTtlMs, @Positive int dlqMaxLength) {
    }

    public boolean esProtegido(String nombre) {
        return recursosProtegidos.contains(nombre);
    }
}
