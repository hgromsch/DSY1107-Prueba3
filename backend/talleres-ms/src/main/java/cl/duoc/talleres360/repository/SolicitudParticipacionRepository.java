package cl.duoc.talleres360.repository;

import cl.duoc.talleres360.model.EstadoSolicitud;
import cl.duoc.talleres360.model.SolicitudParticipacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitudParticipacionRepository extends JpaRepository<SolicitudParticipacion, Long> {

    List<SolicitudParticipacion> findBySolicitanteSubOrderByFechaSolicitudDesc(String solicitanteSub);

    List<SolicitudParticipacion> findByEstadoOrderByFechaSolicitudDesc(EstadoSolicitud estado);

    List<SolicitudParticipacion> findAllByOrderByFechaSolicitudDesc();

    boolean existsByTallerIdAndSolicitanteSubAndEstadoIn(Long tallerId, String solicitanteSub, List<EstadoSolicitud> estados);
}
