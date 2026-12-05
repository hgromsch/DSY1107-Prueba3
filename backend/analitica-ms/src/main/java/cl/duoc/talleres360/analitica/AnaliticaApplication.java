package cl.duoc.talleres360.analitica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * analitica-ms (EP5): consume en tiempo real el stream de solicitudes de
 * Kafka, mantiene métricas de demanda por taller y publica el estado de
 * ocupación en un tópico compactado que leen talleres-ms y notificaciones-ms.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AnaliticaApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnaliticaApplication.class, args);
    }
}
