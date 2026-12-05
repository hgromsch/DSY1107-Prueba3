package cl.duoc.talleres360.analitica.repository;

import cl.duoc.talleres360.analitica.model.EventoProcesado;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EventoProcesadoRepository extends JpaRepository<EventoProcesado, String> {

    List<EventoProcesado> findAllByOrderByProcesadoEnDesc(Pageable pagina);

    /** Cuántos eventos procesó cada partición: muestra el reparto de carga del consumer group. */
    @Query("select e.particion as particion, count(e) as eventos, avg(e.latenciaMs) as latenciaPromedioMs "
            + "from EventoProcesado e group by e.particion order by e.particion")
    List<ResumenParticion> resumenPorParticion();

    @Query("select avg(e.latenciaMs) from EventoProcesado e")
    Double latenciaPromedioMs();

    interface ResumenParticion {
        int getParticion();
        long getEventos();
        Double getLatenciaPromedioMs();
    }
}
