package cl.duoc.talleres360.notificaciones.service;

import cl.duoc.talleres360.notificaciones.evento.ComprobanteEmitido;
import cl.duoc.talleres360.notificaciones.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.notificaciones.model.Comprobante;
import cl.duoc.talleres360.notificaciones.repository.ComprobanteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ComprobanteService {

    private static final Logger log = LoggerFactory.getLogger(ComprobanteService.class);

    private final ComprobanteRepository repository;
    private final NotificacionService notificacionService;
    private final ApplicationEventPublisher eventos;

    public ComprobanteService(ComprobanteRepository repository, NotificacionService notificacionService,
                              ApplicationEventPublisher eventos) {
        this.repository = repository;
        this.notificacionService = notificacionService;
        this.eventos = eventos;
    }

    /**
     * Emite el comprobante de la solicitud aprobada. Idempotente: si la orden
     * llega dos veces (reentrega), se devuelve el comprobante ya emitido.
     */
    @Transactional
    public Comprobante emitir(EventoMensaje orden) {
        var existente = repository.findBySolicitudId(orden.solicitudId());
        if (existente.isPresent()) {
            log.info("La solicitud {} ya tiene comprobante {}: se ignora el duplicado",
                    orden.solicitudId(), existente.get().getCodigo());
            return existente.get();
        }
        Comprobante c = new Comprobante();
        c.setCodigo(codigoPara(orden.solicitudId()));
        c.setSolicitudId(orden.solicitudId());
        c.setTallerId(orden.tallerId());
        c.setTallerNombre(orden.tallerNombre());
        c.setSolicitanteSub(orden.solicitanteSub());
        c.setSolicitanteEmail(orden.solicitanteEmail());
        c.setAprobadorEmail(orden.aprobadorEmail());
        Comprobante emitido = repository.save(c);
        log.info("[COMPROBANTE] Emitido {} para {} (taller \"{}\")",
                emitido.getCodigo(), emitido.getSolicitanteEmail(), emitido.getTallerNombre());

        notificacionService.notificarComprobante(orden.eventoId(), orden.solicitanteSub(),
                orden.solicitanteEmail(), emitido.getCodigo(), orden.tallerNombre());
        eventos.publishEvent(new ComprobanteEmitido(emitido));
        return emitido;
    }

    public List<Comprobante> deUsuario(String sub) {
        return repository.findBySolicitanteSubOrderByEmitidoEnDesc(sub);
    }

    static String codigoPara(Long solicitudId) {
        return String.format("T360-%d-%06d", Year.now().getValue(), solicitudId);
    }
}
