package cl.duoc.talleres360.streaming.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Nombres de tópicos, consumer groups y política de reintentos (sección
 * "streaming" de application.yml). Es el ÚNICO lugar del microservicio donde
 * aparecen: las clases de negocio no conocen Kafka.
 */
@Validated
@ConfigurationProperties(prefix = "streaming")
public record StreamingProperties(Topicos topicos, Grupos grupos, Reintentos reintentos) {

    /** solicitudes = log de hechos de negocio; ocupacion = estado compactado por taller. */
    public record Topicos(@NotBlank String solicitudes, @NotBlank String ocupacion) {
    }

    /** catalogo = este microservicio leyendo el estado de ocupación para el catálogo. */
    public record Grupos(@NotBlank String catalogo) {
    }

    /** Backoff exponencial antes de mandar un mensaje al Dead Letter Topic. */
    public record Reintentos(@Positive int maxIntentos, @Positive long intervaloInicialMs,
                             @Positive double multiplicador, @Positive long intervaloMaximoMs) {
    }
}
