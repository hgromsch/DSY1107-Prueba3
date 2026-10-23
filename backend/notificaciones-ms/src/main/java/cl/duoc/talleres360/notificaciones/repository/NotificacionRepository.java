package cl.duoc.talleres360.notificaciones.repository;

import cl.duoc.talleres360.notificaciones.model.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    boolean existsByEventoId(String eventoId);

    List<Notificacion> findByDestinatarioSubOrderByCreadaEnDesc(String destinatarioSub);
}
