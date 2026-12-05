package cl.duoc.talleres360.analitica.streaming.consumidor;

import cl.duoc.talleres360.analitica.service.FallidosService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Consumer group propio (talleres360-monitor-dlt) sobre los DOS Dead Letter
 * Topics del sistema: registra cada mensaje fallido con la causa que
 * DeadLetterPublishingRecoverer dejó en los headers, para verlo en el front
 * sin entrar a Kafka UI. No reprocesa nada: solo observa.
 */
@Component
public class MonitorDltListener {

    private static final Logger log = LoggerFactory.getLogger(MonitorDltListener.class);

    private final FallidosService fallidos;

    public MonitorDltListener(FallidosService fallidos) {
        this.fallidos = fallidos;
    }

    @KafkaListener(id = "monitor-dlt",
            topics = {"${streaming.topicos.solicitudes-dlt}", "${streaming.topicos.ocupacion-dlt}"},
            groupId = "${streaming.grupos.monitor-dlt}",
            containerFactory = "dltContainerFactory")
    public void recibir(ConsumerRecord<String, String> registro) {
        String topicoOrigen = texto(registro, KafkaHeaders.DLT_ORIGINAL_TOPIC);
        Integer particion = entero(registro, KafkaHeaders.DLT_ORIGINAL_PARTITION);
        Long offset = largo(registro, KafkaHeaders.DLT_ORIGINAL_OFFSET);
        String tipo = texto(registro, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN);
        if (tipo == null) {
            tipo = texto(registro, KafkaHeaders.DLT_EXCEPTION_FQCN);
        }
        // Spring envuelve la causa en "Listener method '...' threw exception; <causa>": se guarda solo la causa.
        String mensaje = texto(registro, KafkaHeaders.DLT_EXCEPTION_MESSAGE);
        if (mensaje != null && mensaje.contains("threw exception; ")) {
            mensaje = mensaje.substring(mensaje.indexOf("threw exception; ") + "threw exception; ".length());
        }
        if (tipo != null && tipo.contains(".")) {
            tipo = tipo.substring(tipo.lastIndexOf('.') + 1);
        }
        log.warn("[DLT-MONITOR] {} <- {}-{}@{} clave={} causa={}", registro.topic(), topicoOrigen, particion,
                offset, registro.key(), mensaje);
        fallidos.registrar(registro.topic(), topicoOrigen, particion, offset, registro.key(), tipo, mensaje,
                registro.value());
    }

    private static String texto(ConsumerRecord<?, ?> r, String nombre) {
        Header h = r.headers().lastHeader(nombre);
        return h == null ? null : new String(h.value(), StandardCharsets.UTF_8);
    }

    private static Integer entero(ConsumerRecord<?, ?> r, String nombre) {
        Header h = r.headers().lastHeader(nombre);
        return h == null || h.value().length != 4 ? null : ByteBuffer.wrap(h.value()).getInt();
    }

    private static Long largo(ConsumerRecord<?, ?> r, String nombre) {
        Header h = r.headers().lastHeader(nombre);
        return h == null || h.value().length != 8 ? null : ByteBuffer.wrap(h.value()).getLong();
    }
}
