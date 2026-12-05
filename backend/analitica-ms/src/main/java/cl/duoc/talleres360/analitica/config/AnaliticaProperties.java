package cl.duoc.talleres360.analitica.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Reglas de negocio de la analítica: desde qué porcentaje un taller se
 * considera de demanda MEDIA o ALTA (sección "analitica" de application.yml).
 */
@Validated
@ConfigurationProperties(prefix = "analitica")
public record AnaliticaProperties(Umbrales umbrales) {

    public record Umbrales(@Min(1) @Max(100) int media, @Min(1) @Max(100) int alta) {
    }
}
