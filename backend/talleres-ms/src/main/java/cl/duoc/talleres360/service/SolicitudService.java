package cl.duoc.talleres360.service;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.exception.EstadoInvalidoException;
import cl.duoc.talleres360.exception.RecursoNoEncontradoException;
import cl.duoc.talleres360.model.EstadoSolicitud;
import cl.duoc.talleres360.model.SolicitudParticipacion;
import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.repository.SolicitudParticipacionRepository;
import cl.duoc.talleres360.repository.TallerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class SolicitudService {

    private static final List<EstadoSolicitud> ESTADOS_ACTIVOS = List.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.APROBADA);

    private final SolicitudParticipacionRepository solicitudRepository;
    private final TallerRepository tallerRepository;
    // Los eventos se publican en memoria; la capa de mensajería
    // (PublicadorEventos) los envía a RabbitMQ después del commit.
    private final ApplicationEventPublisher eventos;

    public SolicitudService(SolicitudParticipacionRepository solicitudRepository, TallerRepository tallerRepository,
                            ApplicationEventPublisher eventos) {
        this.solicitudRepository = solicitudRepository;
        this.tallerRepository = tallerRepository;
        this.eventos = eventos;
    }

    @Transactional
    public SolicitudParticipacion solicitar(Long tallerId, String solicitanteSub, String solicitanteEmail) {
        Taller taller = tallerRepository.findById(tallerId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el taller " + tallerId));

        if (!taller.isActivo()) {
            throw new EstadoInvalidoException("El taller no está disponible para solicitudes");
        }
        if (taller.getCuposDisponibles() == null || taller.getCuposDisponibles() <= 0) {
            throw new EstadoInvalidoException("El taller no tiene cupos disponibles");
        }
        boolean yaSolicitado = solicitudRepository.existsByTallerIdAndSolicitanteSubAndEstadoIn(
                tallerId, solicitanteSub, ESTADOS_ACTIVOS);
        if (yaSolicitado) {
            throw new EstadoInvalidoException("Ya existe una solicitud vigente para este taller");
        }

        SolicitudParticipacion solicitud = new SolicitudParticipacion();
        solicitud.setTaller(taller);
        solicitud.setSolicitanteSub(solicitanteSub);
        solicitud.setSolicitanteEmail(solicitanteEmail);
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        solicitud.setFechaSolicitud(Instant.now());
        SolicitudParticipacion guardada = solicitudRepository.save(solicitud);
        eventos.publishEvent(EventoDominio.deSolicitud(TipoEvento.SOLICITUD_CREADA, guardada));
        return guardada;
    }

    public List<SolicitudParticipacion> listarMias(String solicitanteSub) {
        return solicitudRepository.findBySolicitanteSubOrderByFechaSolicitudDesc(solicitanteSub);
    }

    public List<SolicitudParticipacion> listarTodas() {
        return solicitudRepository.findAllByOrderByFechaSolicitudDesc();
    }

    public List<SolicitudParticipacion> listarPendientes() {
        return solicitudRepository.findByEstadoOrderByFechaSolicitudDesc(EstadoSolicitud.PENDIENTE);
    }

    @Transactional
    public SolicitudParticipacion aprobar(Long id, String aprobadorSub, String aprobadorEmail, String comentario) {
        SolicitudParticipacion solicitud = obtenerPendiente(id);
        Taller taller = solicitud.getTaller();
        if (taller.getCuposDisponibles() == null || taller.getCuposDisponibles() <= 0) {
            throw new EstadoInvalidoException("El taller ya no tiene cupos disponibles");
        }
        taller.setCuposDisponibles(taller.getCuposDisponibles() - 1);
        tallerRepository.save(taller);

        solicitud.setEstado(EstadoSolicitud.APROBADA);
        solicitud.setAprobadorSub(aprobadorSub);
        solicitud.setAprobadorEmail(aprobadorEmail);
        solicitud.setComentario(comentario);
        solicitud.setFechaResolucion(Instant.now());
        SolicitudParticipacion aprobada = solicitudRepository.save(solicitud);
        eventos.publishEvent(EventoDominio.deSolicitud(TipoEvento.SOLICITUD_APROBADA, aprobada));
        return aprobada;
    }

    @Transactional
    public SolicitudParticipacion rechazar(Long id, String aprobadorSub, String aprobadorEmail, String comentario) {
        SolicitudParticipacion solicitud = obtenerPendiente(id);
        solicitud.setEstado(EstadoSolicitud.RECHAZADA);
        solicitud.setAprobadorSub(aprobadorSub);
        solicitud.setAprobadorEmail(aprobadorEmail);
        solicitud.setComentario(comentario);
        solicitud.setFechaResolucion(Instant.now());
        SolicitudParticipacion rechazada = solicitudRepository.save(solicitud);
        eventos.publishEvent(EventoDominio.deSolicitud(TipoEvento.SOLICITUD_RECHAZADA, rechazada));
        return rechazada;
    }

    private SolicitudParticipacion obtenerPendiente(Long id) {
        SolicitudParticipacion solicitud = solicitudRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la solicitud " + id));
        if (solicitud.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new EstadoInvalidoException("La solicitud ya fue resuelta (" + solicitud.getEstado() + ")");
        }
        return solicitud;
    }
}
