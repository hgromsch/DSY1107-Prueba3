package cl.duoc.talleres360.analitica.streaming.consumidor;

import cl.duoc.talleres360.analitica.service.AnaliticaService;
import cl.duoc.talleres360.analitica.service.AnaliticaService.EstadoOcupacion;
import cl.duoc.talleres360.analitica.service.AnaliticaService.HechoSolicitud;
import cl.duoc.talleres360.analitica.streaming.evento.SolicitudEventoDTO;
import cl.duoc.talleres360.analitica.streaming.productor.PublicadorOcupacion;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del stream de solicitudes, consumer group talleres360-analitica.
 *
 * concurrency = 3 -> tres consumidores del MISMO grupo: Kafka les reparte
 * las 3 particiones (una a cada uno) y procesan en paralelo. Si una
 * instancia cae, sus particiones se reasignan a las otras (rebalanceo).
 *
 * Esta clase es solo el adaptador de mensajería: contexto de log,
 * validación, traducción a {@link HechoSolicitud}, llamada al dominio y
 * publicación del resultado. Reintentos y DLT: KafkaErrorConfig.
 */
@Component
public class SolicitudesListener {

    private static final Logger log = LoggerFactory.getLogger(SolicitudesListener.class);

    private final ValidadorEventos validador;
    private final AnaliticaService analitica;
    private final PublicadorOcupacion publicador;

    public SolicitudesListener(ValidadorEventos validador, AnaliticaService analitica, PublicadorOcupacion publicador) {
        this.validador = validador;
        this.analitica = analitica;
        this.publicador = publicador;
    }

    @KafkaListener(id = "analitica-solicitudes",
            topics = "${streaming.topicos.solicitudes}",
            groupId = "${streaming.grupos.analitica}",
            concurrency = "${streaming.grupos.consumidores}")
    public void recibir(ConsumerRecord<String, SolicitudEventoDTO> registro) {
        try (var ctx = ContextoLog.de(registro)) {
            SolicitudEventoDTO e = validador.validar(registro.value());
            MDC.put("eventoId", e.eventoId());
            if (!String.valueOf(e.tallerId()).equals(registro.key())) {
                // La clave decide la partición: si no coincide, el orden por taller no está garantizado.
                log.warn("[KAFKA-CONSUMIDOR] clave {} distinta de tallerId {}", registro.key(), e.tallerId());
            }
            log.info("[KAFKA-CONSUMIDOR] {} taller={} recibido", e.tipo(), e.tallerId());

            EstadoOcupacion estado = analitica.procesar(new HechoSolicitud(
                    e.eventoId(), e.tipo(), e.ocurridoEn(), e.tallerId(), e.tallerNombre(), e.categoria(),
                    e.cuposTotales(), e.cuposDisponibles(), e.fechaSolicitud(),
                    registro.partition(), registro.offset(), Thread.currentThread().getName()));

            publicador.publicar(estado);
        }
    }
}
