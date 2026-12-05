package cl.duoc.talleres360.notificaciones.streaming.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Tópico, consumer group y reintentos (sección "streaming" de application.yml). */
@Validated
@ConfigurationProperties(prefix = "streaming")
public record StreamingProperties(Topicos topicos, Grupos grupos, Reintentos reintentos) {

    public record Topicos(@NotBlank String ocupacion) {
    }

    /** alertas = este microservicio; recibe TODOS los estados de ocupación, igual que talleres360-catalogo. */
    public record Grupos(@NotBlank String alertas) {
    }

    public record Reintentos(@Positive int maxIntentos, @Positive long intervaloInicialMs,
                             @Positive double multiplicador, @Positive long intervaloMaximoMs) {
    }
}
