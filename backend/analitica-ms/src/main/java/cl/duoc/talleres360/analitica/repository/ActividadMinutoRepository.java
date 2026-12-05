package cl.duoc.talleres360.analitica.repository;

import cl.duoc.talleres360.analitica.model.ActividadMinuto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ActividadMinutoRepository extends JpaRepository<ActividadMinuto, Instant> {
    List<ActividadMinuto> findByMinutoGreaterThanEqualOrderByMinutoAsc(Instant desde);
}
