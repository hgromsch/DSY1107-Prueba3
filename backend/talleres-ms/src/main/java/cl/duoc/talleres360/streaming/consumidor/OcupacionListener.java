package cl.duoc.talleres360.streaming.consumidor;

import cl.duoc.talleres360.service.TallerService;
import cl.duoc.talleres360.streaming.evento.OcupacionTallerDTO;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del tópico compactado de ocupación (group talleres360-catalogo).
 *
 * Solo hace de "adaptador": pone contexto en el log, valida el payload y
 * traduce el evento a una llamada de dominio (TallerService). Los reintentos
 * y el Dead Letter Topic los resuelve el DefaultErrorHandler (KafkaErrorConfig).
 *
 * Como el tópico está compactado, al arrancar este grupo por primera vez lee
 * el último estado de TODOS los talleres y deja el catálogo al día.
 */
@Component
public class OcupacionListener {

    private static final Logger log = LoggerFactory.getLogger(OcupacionListener.class);

    private final ValidadorEventos validador;
    private final TallerService tallerService;

    public OcupacionListener(ValidadorEventos validador, TallerService tallerService) {
        this.validador = validador;
        this.tallerService = tallerService;
    }

    @KafkaListener(id = "catalogo-ocupacion",
            topics = "${streaming.topicos.ocupacion}",
            groupId = "${streaming.grupos.catalogo}",
            concurrency = "1")
    public void recibir(ConsumerRecord<String, OcupacionTallerDTO> registro) {
        try (var ctx = ContextoLog.de(registro)) {
            OcupacionTallerDTO evento = validador.validar(registro.value());
            MDC.put("eventoId", evento.eventoId());
            boolean aplicado = tallerService.actualizarDemanda(evento.tallerId(), evento.nivelDemanda(),
                    evento.ocupacionPct(), evento.calculadoEn());
            log.info("[KAFKA-CONSUMIDOR] ocupación taller={} nivel={} ({}%) -> {}", evento.tallerId(),
                    evento.nivelDemanda(), evento.ocupacionPct(), aplicado ? "catálogo actualizado" : "ignorado (antiguo o taller inexistente)");
        }
    }
}
