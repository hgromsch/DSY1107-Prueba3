package cl.duoc.talleres360.service;

import cl.duoc.talleres360.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.model.EventoAuditoria;
import cl.duoc.talleres360.repository.EventoAuditoriaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AuditoriaService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);
    private static final int MAX_PAYLOAD = 4000;

    private final EventoAuditoriaRepository repository;

    public AuditoriaService(EventoAuditoriaRepository repository) {
        this.repository = repository;
    }

    /** Idempotente: un evento reentregado (mismo eventoId) no se vuelve a registrar. */
    @Transactional
    public void registrar(EventoMensaje evento, String exchange, String routingKey, String payload) {
        if (repository.existsByEventoId(evento.eventoId())) {
            log.info("Evento {} ya estaba auditado: se ignora el duplicado", evento.eventoId());
            return;
        }
        EventoAuditoria registro = new EventoAuditoria();
        registro.setEventoId(evento.eventoId());
        registro.setTipo(evento.tipo());
        registro.setOrigen(evento.origen());
        registro.setExchange(exchange);
        registro.setRoutingKey(routingKey);
        registro.setOcurridoEn(evento.ocurridoEn());
        registro.setPayload(payload.length() > MAX_PAYLOAD ? payload.substring(0, MAX_PAYLOAD) : payload);
        repository.save(registro);
    }

    public List<EventoAuditoria> ultimos() {
        return repository.findTop100ByOrderByRecibidoEnDesc();
    }
}
