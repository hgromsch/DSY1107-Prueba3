package cl.duoc.talleres360.analitica.streaming.productor;

import cl.duoc.talleres360.analitica.service.AnaliticaService.EstadoOcupacion;
import cl.duoc.talleres360.analitica.streaming.config.StreamingProperties;
import cl.duoc.talleres360.analitica.streaming.evento.OcupacionTallerDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Productor del tópico compactado de ocupación (clave = tallerId).
 *
 * A diferencia del productor de talleres-ms, aquí el envío es SÍNCRONO: se
 * llama desde el consumidor y, si Kafka no confirma, la excepción hace que
 * el error handler reintente el registro de entrada (el offset no avanza).
 * Así ningún cambio de ocupación se pierde: consumir-procesar-producir con
 * entrega "al menos una vez".
 */
@Component
public class PublicadorOcupacion {

    private static final Logger log = LoggerFactory.getLogger(PublicadorOcupacion.class);
    private static final long ESPERA_CONFIRMACION_S = 10;

    private final KafkaTemplate<String, OcupacionTallerDTO> kafkaTemplate;
    private final StreamingProperties props;

    public PublicadorOcupacion(KafkaTemplate<String, OcupacionTallerDTO> kafkaTemplate, StreamingProperties props) {
        this.kafkaTemplate = kafkaTemplate;
        this.props = props;
    }

    public void publicar(EstadoOcupacion estado) {
        OcupacionTallerDTO dto = aDto(estado);
        try {
            var meta = kafkaTemplate.send(props.topicos().ocupacion(), String.valueOf(dto.tallerId()), dto)
                    .get(ESPERA_CONFIRMACION_S, TimeUnit.SECONDS).getRecordMetadata();
            log.info("[KAFKA-PRODUCTOR] ocupación taller={} nivel={} -> {} particion={} offset={}",
                    dto.tallerId(), dto.nivelDemanda(), meta.topic(), meta.partition(), meta.offset());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrumpido publicando ocupación del taller " + dto.tallerId(), e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka no confirmó la ocupación del taller " + dto.tallerId(), e);
        }
    }

    static OcupacionTallerDTO aDto(EstadoOcupacion e) {
        return new OcupacionTallerDTO(
                "ocupacion:" + e.eventoOrigenId(), OcupacionTallerDTO.VERSION_ACTUAL, e.eventoOrigenId(),
                e.tallerId(), e.tallerNombre(), e.cuposTotales(), e.cuposDisponibles(),
                (int) e.pendientes(), e.ocupacionPct(), e.demandaPct(), e.nivel().name(),
                e.nivelAnterior() == null ? null : e.nivelAnterior().name(), e.calculadoEn());
    }
}
