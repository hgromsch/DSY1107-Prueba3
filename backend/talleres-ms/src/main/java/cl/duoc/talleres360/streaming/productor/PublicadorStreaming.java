package cl.duoc.talleres360.streaming.productor;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.streaming.config.StreamingProperties;
import cl.duoc.talleres360.streaming.evento.SolicitudEventoDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Productor Kafka (EP5). Escucha los MISMOS eventos de dominio que
 * PublicadorEventos (RabbitMQ), en paralelo e independiente: Kafka complementa
 * la mensajería existente sin tocarla.
 *
 * - RabbitMQ: órdenes de trabajo punto a punto (notificar, emitir comprobante).
 * - Kafka: el registro histórico de hechos, reprocesable, que leen la
 *   analítica en tiempo real y cualquier consumidor futuro.
 *
 * Se publica AFTER_COMMIT y de forma asíncrona: si Kafka no responde, la
 * respuesta HTTP ya se confirmó y el fallo queda en el log con su contexto.
 */
@Component
public class PublicadorStreaming {

    private static final Logger log = LoggerFactory.getLogger(PublicadorStreaming.class);
    static final String ORIGEN = "talleres-ms";

    private final KafkaTemplate<String, SolicitudEventoDTO> kafkaTemplate;
    private final StreamingProperties props;

    public PublicadorStreaming(KafkaTemplate<String, SolicitudEventoDTO> kafkaTemplate, StreamingProperties props) {
        this.kafkaTemplate = kafkaTemplate;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alOcurrir(EventoDominio evento) {
        SolicitudEventoDTO dto = aDto(evento);
        String topico = props.topicos().solicitudes();
        // Clave = tallerId: todos los eventos de un taller van a la MISMA
        // partición, así el consumidor los procesa en el orden en que ocurrieron.
        String clave = String.valueOf(dto.tallerId());
        try {
            kafkaTemplate.send(topico, clave, dto).whenComplete((resultado, error) -> {
                if (error != null) {
                    log.error("[KAFKA-PRODUCTOR] Falló {} eventoId={} topico={} clave={}: {}",
                            dto.tipo(), dto.eventoId(), topico, clave, error.getMessage());
                } else {
                    registrarExito(dto, resultado);
                }
            });
        } catch (RuntimeException e) {
            // Metadatos no disponibles (broker caído más de max.block.ms): no se
            // propaga a la petición HTTP, que ya terminó bien.
            log.error("[KAFKA-PRODUCTOR] No se pudo enviar {} eventoId={}: {}", dto.tipo(), dto.eventoId(), e.getMessage());
        }
    }

    private void registrarExito(SolicitudEventoDTO dto, SendResult<String, SolicitudEventoDTO> resultado) {
        var meta = resultado.getRecordMetadata();
        log.info("[KAFKA-PRODUCTOR] {} -> {} particion={} offset={} clave={} eventoId={}",
                dto.tipo(), meta.topic(), meta.partition(), meta.offset(), dto.tallerId(), dto.eventoId());
    }

    SolicitudEventoDTO aDto(EventoDominio e) {
        return new SolicitudEventoDTO(
                e.eventoId(), SolicitudEventoDTO.VERSION_ACTUAL, e.tipo().name(), e.ocurridoEn(), ORIGEN,
                e.tallerId(), e.tallerNombre(), e.categoria(), e.cuposTotales(), e.cuposDisponibles(),
                e.solicitudId(), e.estadoSolicitud(), e.fechaSolicitud());
    }
}
