package cl.duoc.talleres360.analitica.streaming.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Tópicos, consumer groups y reintentos (sección "streaming" de application.yml):
 * el único lugar de analitica-ms donde aparecen esos nombres.
 */
@Validated
@ConfigurationProperties(prefix = "streaming")
public record StreamingProperties(Topicos topicos, Grupos grupos, Reintentos reintentos) {

    /**
     * @param solicitudes     entrada: log de hechos de negocio
     * @param ocupacion       salida: estado compactado por taller
     * @param solicitudesDlt  mensajes de solicitudes que no se pudieron procesar
     * @param ocupacionDlt    mensajes de ocupación rechazados por sus consumidores
     */
    public record Topicos(@NotBlank String solicitudes, @NotBlank String ocupacion,
                          @NotBlank String solicitudesDlt, @NotBlank String ocupacionDlt) {
    }

    /**
     * @param analitica        grupo que reparte las 3 particiones entre {@code consumidores} hilos/instancias
     * @param consumidores     concurrencia del listener (= particiones del tópico)
     * @param monitorDlt       grupo independiente que registra lo que cae a los DLT
     */
    public record Grupos(@NotBlank String analitica, @Positive int consumidores, @NotBlank String monitorDlt) {
    }

    public record Reintentos(@Positive int maxIntentos, @Positive long intervaloInicialMs,
                             @Positive double multiplicador, @Positive long intervaloMaximoMs) {
    }
}
