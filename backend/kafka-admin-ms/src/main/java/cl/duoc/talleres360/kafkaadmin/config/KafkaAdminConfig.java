package cl.duoc.talleres360.kafkaadmin.config;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * AdminClient compartido (se crea con la misma configuración de
 * spring.kafka.*) y declaración de los tópicos del sistema.
 *
 * KafkaAdmin, al arrancar, crea los NewTopic que falten y, con
 * spring.kafka.admin.modify-topic-configs=true, corrige la configuración de
 * los existentes: la topología queda versionada en código y es replicable.
 */
@Configuration
public class KafkaAdminConfig {

    @Bean(destroyMethod = "close")
    public AdminClient adminClient(KafkaAdmin kafkaAdmin) {
        return AdminClient.create(kafkaAdmin.getConfigurationProperties());
    }

    @Bean
    public KafkaAdmin.NewTopics topicosDelSistema(KafkaAdminProperties props) {
        return new KafkaAdmin.NewTopics(props.topicos().stream()
                .map(t -> TopicBuilder.name(t.nombre())
                        .partitions(t.particiones())
                        .replicas(t.replicas())
                        .configs(t.configuracion() == null ? java.util.Map.of() : t.configuracion())
                        .build())
                .toArray(NewTopic[]::new));
    }
}
