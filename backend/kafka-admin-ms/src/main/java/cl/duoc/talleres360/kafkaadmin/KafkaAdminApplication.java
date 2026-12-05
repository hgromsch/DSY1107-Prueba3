package cl.duoc.talleres360.kafkaadmin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * kafka-admin-ms (EP5): capa de gestión de la plataforma de streaming. Crea,
 * modifica, inspecciona y elimina tópicos y su configuración, y supervisa
 * los consumer groups (offsets, lag, miembros) usando el AdminClient de Kafka.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class KafkaAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(KafkaAdminApplication.class, args);
    }
}
