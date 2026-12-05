package cl.duoc.talleres360.notificaciones.streaming.config;

import cl.duoc.talleres360.notificaciones.streaming.consumidor.EventoInvalidoException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejo de errores de TODOS los @KafkaListener del microservicio
 * (Spring Boot lo conecta solo al container factory por defecto):
 *
 *  1. Error transitorio (BD caída, timeout): reintenta con backoff
 *     exponencial (1 s, 2 s, 4 s) sin perder el orden de la partición.
 *  2. Payload ilegible (JSON roto, lo marca ErrorHandlingDeserializer) o
 *     inválido (EventoInvalidoException): NO se reintenta, no tiene arreglo.
 *  3. Agotados los reintentos (o caso 2): el mensaje se publica en
 *     "<tópico>.DLT", en la misma partición, con la excepción en los headers,
 *     y el consumidor sigue con el siguiente: un mensaje defectuoso nunca
 *     detiene el flujo.
 */
@Configuration
@EnableConfigurationProperties(StreamingProperties.class)
public class KafkaErrorConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorConfig.class);
    public static final String SUFIJO_DLT = ".DLT";

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> kafkaTemplate,
                                                 KafkaProperties kafkaProperties,
                                                 ObjectProvider<SslBundles> sslBundles,
                                                 StreamingProperties props) {
        // Un payload ilegible se reenvía al DLT tal como llegó (bytes); uno
        // válido pero rechazado, como JSON con el serializer normal.
        Map<String, Object> config = new HashMap<>(kafkaProperties.buildProducerProperties(sslBundles.getIfAvailable()));
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class);
        KafkaTemplate<Object, Object> plantillaBytes = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(config));
        Map<Class<?>, KafkaOperations<?, ?>> plantillas = new LinkedHashMap<>();
        plantillas.put(byte[].class, plantillaBytes);
        plantillas.put(Object.class, kafkaTemplate);
        // Destino explícito "<tópico>.DLT", MISMA partición (el DLT tiene las mismas
        // 3 particiones): coincide con kafka/scripts/topicos.conf. Los brokers
        // no crean tópicos solos (auto.create.topics.enable=false).
        DeadLetterPublishingRecoverer dlt = new DeadLetterPublishingRecoverer(plantillas,
                (registro, error) -> new TopicPartition(registro.topic() + SUFIJO_DLT, registro.partition()));

        ConsumerRecordRecoverer recuperador = (registro, error) -> {
            log.error("[KAFKA-DLT] {}-{}@{} clave={} -> {}.DLT | {}", registro.topic(), registro.partition(),
                    registro.offset(), registro.key(), registro.topic(), causa(error));
            dlt.accept(registro, error);
        };

        var r = props.reintentos();
        var backoff = new ExponentialBackOffWithMaxRetries(r.maxIntentos());
        backoff.setInitialInterval(r.intervaloInicialMs());
        backoff.setMultiplier(r.multiplicador());
        backoff.setMaxInterval(r.intervaloMaximoMs());

        DefaultErrorHandler handler = new DefaultErrorHandler(recuperador, backoff);
        handler.addNotRetryableExceptions(EventoInvalidoException.class);
        handler.setRetryListeners((ConsumerRecord<?, ?> registro, Exception error, int intento) ->
                log.warn("[KAFKA-ERROR] fallo de entrega {} (máx. reintentos {}) {}-{}@{}: {}", intento, r.maxIntentos(),
                        registro.topic(), registro.partition(), registro.offset(), causa(error)));
        return handler;
    }

    private static String causa(Throwable error) {
        Throwable t = error;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
