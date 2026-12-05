package cl.duoc.talleres360.kafkaadmin.exception;

/** El clúster no respondió dentro del timeout configurado (502 hacia el cliente). */
public class KafkaNoDisponibleException extends RuntimeException {
    public KafkaNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
