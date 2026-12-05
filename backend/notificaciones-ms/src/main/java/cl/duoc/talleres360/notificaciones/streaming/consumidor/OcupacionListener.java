package cl.duoc.talleres360.notificaciones.streaming.consumidor;

import cl.duoc.talleres360.notificaciones.service.NotificacionService;
import cl.duoc.talleres360.notificaciones.streaming.evento.OcupacionTallerDTO;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del tópico de ocupación, consumer group talleres360-alertas-ocupacion.
 *
 * Es un grupo DISTINTO al de talleres-ms (talleres360-catalogo): cada grupo
 * recibe todos los mensajes (publicación/suscripción), así dos
 * microservicios reaccionan al mismo cambio con responsabilidades distintas:
 * uno actualiza el catálogo, este avisa a los aprobadores.
 */
@Component
public class OcupacionListener {

    private static final Logger log = LoggerFactory.getLogger(OcupacionListener.class);

    private final ValidadorEventos validador;
    private final NotificacionService notificaciones;

    public OcupacionListener(ValidadorEventos validador, NotificacionService notificaciones) {
        this.validador = validador;
        this.notificaciones = notificaciones;
    }

    @KafkaListener(id = "alertas-ocupacion",
            topics = "${streaming.topicos.ocupacion}",
            groupId = "${streaming.grupos.alertas}",
            concurrency = "1")
    public void recibir(ConsumerRecord<String, OcupacionTallerDTO> registro) {
        try (var ctx = ContextoLog.de(registro)) {
            OcupacionTallerDTO e = validador.validar(registro.value());
            MDC.put("eventoId", e.eventoId());
            boolean alerta = notificaciones.alertarOcupacion(e.eventoId(), e.tallerId(), e.tallerNombre(),
                    e.nivelAnterior(), e.nivelDemanda(), e.ocupacionPct(), e.demandaPct(), e.cuposDisponibles(),
                    e.pendientes());
            log.info("[KAFKA-CONSUMIDOR] ocupación taller={} {} -> {}: {}", e.tallerId(), e.nivelAnterior(),
                    e.nivelDemanda(), alerta ? "alerta creada" : "sin alerta");
        }
    }
}
