package cl.duoc.talleres360.kafkaadmin.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Política de tópicos de Talleres360 (sección "kafka-admin" de application.yml).
 *
 * @param topicos            tópicos que el sistema necesita, con particiones, réplicas y
 *                           configuración: se crean/corrigen al arrancar y con POST /sincronizar
 *                           (mismos valores que kafka/scripts/topicos.conf)
 * @param clavesEditables    configuraciones de tópico que la API permite cambiar
 * @param timeoutSegundos    espera máxima de cada operación del AdminClient
 */
@Validated
@ConfigurationProperties(prefix = "kafka-admin")
public record KafkaAdminProperties(@Valid List<TopicoDeclarado> topicos,
                                   Set<String> clavesEditables,
                                   @Min(1) @Max(60) int timeoutSegundos) {

    public record TopicoDeclarado(@NotBlank String nombre, @Min(1) int particiones, @Min(1) @Max(3) short replicas,
                                  Map<String, String> configuracion) {
    }

    /** Los tópicos declarados son la topología del sistema: no se pueden eliminar por la API. */
    public boolean esProtegido(String nombre) {
        return topicos.stream().anyMatch(t -> t.nombre().equals(nombre)) || nombre.startsWith("__");
    }
}
