package cl.duoc.talleres360.repository;

import cl.duoc.talleres360.model.Taller;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TallerRepository extends JpaRepository<Taller, Long> {

    java.util.List<Taller> findByActivoTrue();
}
