package cl.duoc.talleres360.notificaciones.streaming.consumidor;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;

/**
 * Pone en el MDC (contexto del log) de dónde viene el mensaje que se está
 * procesando: cualquier línea de log, incluida la de un error, queda con
 * tópico, partición, offset y clave. Se limpia al cerrar (try-with-resources).
 */
public final class ContextoLog implements AutoCloseable {

    private ContextoLog() {
    }

    public static ContextoLog de(ConsumerRecord<?, ?> registro) {
        MDC.put("topico", registro.topic());
        MDC.put("particion", String.valueOf(registro.partition()));
        MDC.put("offset", String.valueOf(registro.offset()));
        MDC.put("clave", String.valueOf(registro.key()));
        return new ContextoLog();
    }

    @Override
    public void close() {
        MDC.remove("topico");
        MDC.remove("particion");
        MDC.remove("offset");
        MDC.remove("clave");
        MDC.remove("eventoId");
    }
}
