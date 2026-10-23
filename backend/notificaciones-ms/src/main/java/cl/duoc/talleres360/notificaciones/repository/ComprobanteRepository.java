package cl.duoc.talleres360.notificaciones.repository;

import cl.duoc.talleres360.notificaciones.model.Comprobante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComprobanteRepository extends JpaRepository<Comprobante, Long> {

    Optional<Comprobante> findBySolicitudId(Long solicitudId);

    List<Comprobante> findBySolicitanteSubOrderByEmitidoEnDesc(String solicitanteSub);
}
