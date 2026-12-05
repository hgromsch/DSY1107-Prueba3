package cl.duoc.talleres360.analitica.repository;

import cl.duoc.talleres360.analitica.model.EventoFallido;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoFallidoRepository extends JpaRepository<EventoFallido, Long> {
    List<EventoFallido> findAllByOrderByRecibidoEnDesc(Pageable pagina);
}
