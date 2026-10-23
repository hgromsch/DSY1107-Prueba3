package cl.duoc.talleres360.notificaciones.service;

import cl.duoc.talleres360.notificaciones.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.notificaciones.model.Notificacion;
import cl.duoc.talleres360.notificaciones.repository.NotificacionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Arma el texto del aviso según el tipo de evento, lo guarda (bandeja in-app)
 * y simula el envío por correo dejando el detalle en el log.
 */
@Service
@Transactional(readOnly = true)
public class NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionService.class);

    private final NotificacionRepository repository;

    public NotificacionService(NotificacionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void notificarCambioDeSolicitud(EventoMensaje evento) {
        String titulo;
        String texto;
        switch (evento.tipo()) {
            case "SOLICITUD_CREADA" -> {
                titulo = "Recibimos tu solicitud";
                texto = "Tu solicitud para el taller \"" + evento.tallerNombre() + "\" quedó pendiente de aprobación.";
            }
            case "SOLICITUD_APROBADA" -> {
                titulo = "¡Solicitud aprobada!";
                texto = "Fuiste aceptado/a en \"" + evento.tallerNombre() + "\". Tu comprobante se está generando."
                        + comentario(evento);
            }
            case "SOLICITUD_RECHAZADA" -> {
                titulo = "Solicitud rechazada";
                texto = "Tu solicitud para \"" + evento.tallerNombre() + "\" no fue aprobada." + comentario(evento);
            }
            default -> {
                log.info("Evento {} de tipo {} no genera notificación", evento.eventoId(), evento.tipo());
                return;
            }
        }
        guardar(evento.eventoId(), evento.solicitanteSub(), evento.solicitanteEmail(), evento.tipo(), titulo, texto);
    }

    /** Aviso que dispara el propio microservicio al emitir un comprobante. */
    @Transactional
    public void notificarComprobante(String eventoId, String sub, String email, String codigo, String taller) {
        guardar(eventoId + ":comprobante", sub, email, "COMPROBANTE_EMITIDO",
                "Tu comprobante está listo",
                "Comprobante " + codigo + " de inscripción a \"" + taller + "\". Preséntalo el día del taller.");
    }

    public List<Notificacion> deUsuario(String sub) {
        return repository.findByDestinatarioSubOrderByCreadaEnDesc(sub);
    }

    private void guardar(String eventoId, String sub, String email, String tipo, String titulo, String texto) {
        if (repository.existsByEventoId(eventoId)) {
            log.info("Notificación del evento {} ya existe: se ignora el duplicado", eventoId);
            return;
        }
        Notificacion n = new Notificacion();
        n.setEventoId(eventoId);
        n.setDestinatarioSub(sub);
        n.setDestinatarioEmail(email);
        n.setTipo(tipo);
        n.setTitulo(titulo);
        n.setMensaje(texto);
        repository.save(n);
        log.info("[EMAIL SIMULADO] Para: {} | Asunto: {} | {}", email, titulo, texto);
    }

    private static String comentario(EventoMensaje evento) {
        return evento.comentario() == null || evento.comentario().isBlank()
                ? "" : " Comentario: " + evento.comentario();
    }
}
