package cl.duoc.talleres360.kafkaadmin.service;

import cl.duoc.talleres360.kafkaadmin.exception.KafkaNoDisponibleException;
import org.apache.kafka.common.KafkaFuture;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Espera un KafkaFuture del AdminClient con timeout y devuelve la excepción REAL de Kafka (no la envoltura). */
final class AdminKafka {

    private AdminKafka() {
    }

    static <T> T esperar(KafkaFuture<T> futuro, int timeoutSegundos, String operacion) {
        try {
            return futuro.get(timeoutSegundos, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaNoDisponibleException("Interrumpido: " + operacion, e);
        } catch (TimeoutException e) {
            throw new KafkaNoDisponibleException("Kafka no respondió en " + timeoutSegundos + " s: " + operacion, e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;   // TopicExistsException, UnknownTopicOrPartitionException, ... (ver GlobalExceptionHandler)
            }
            throw new KafkaNoDisponibleException(operacion + ": " + e.getCause().getMessage(), e.getCause());
        }
    }
}
