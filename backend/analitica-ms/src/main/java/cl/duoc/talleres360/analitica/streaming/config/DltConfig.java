package cl.duoc.talleres360.analitica.streaming.config;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Contenedor aparte para el monitor de los Dead Letter Topics: lee el valor
 * como TEXTO (lo que haya llegado, aunque no sea JSON) y, si su propio
 * procesamiento falla, reintenta 2 veces y sigue (un DLT no tiene "DLT").
 */
@Configuration
public class DltConfig {

    private static final Logger log = LoggerFactory.getLogger(DltConfig.class);

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> dltContainerFactory(
            KafkaProperties kafkaProperties, ObjectProvider<SslBundles> sslBundles) {
        Map<String, Object> config = new HashMap<>(kafkaProperties.buildConsumerProperties(sslBundles.getIfAvailable()));
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(config));
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setCommonErrorHandler(new DefaultErrorHandler((registro, error) ->
                log.error("[DLT-MONITOR] no se pudo registrar {}-{}@{}: {}", registro.topic(),
                        registro.partition(), registro.offset(), error.getMessage()),
                new FixedBackOff(1000L, 2L)));
        return factory;
    }
}
