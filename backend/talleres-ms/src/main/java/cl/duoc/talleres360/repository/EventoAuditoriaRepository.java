package cl.duoc.talleres360.repository;

import cl.duoc.talleres360.model.EventoAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoAuditoriaRepository extends JpaRepository<EventoAuditoria, Long> {

    boolean existsByEventoId(String eventoId);

    List<EventoAuditoria> findTop100ByOrderByRecibidoEnDesc();
}
