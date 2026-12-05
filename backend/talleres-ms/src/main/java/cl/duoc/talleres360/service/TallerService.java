package cl.duoc.talleres360.service;

import cl.duoc.talleres360.dto.TallerRequest;
import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.exception.RecursoNoEncontradoException;
import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.repository.TallerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TallerService {

    private final TallerRepository tallerRepository;
    private final ApplicationEventPublisher eventos;

    public TallerService(TallerRepository tallerRepository, ApplicationEventPublisher eventos) {
        this.tallerRepository = tallerRepository;
        this.eventos = eventos;
    }

    public List<Taller> listarActivos() {
        return tallerRepository.findByActivoTrue();
    }

    public List<Taller> listarTodos() {
        return tallerRepository.findAll();
    }

    public Taller buscarPorId(Long id) {
        return tallerRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el taller " + id));
    }

    @Transactional
    public Taller crear(TallerRequest request) {
        Taller taller = new Taller();
        taller.setNombre(request.nombre());
        taller.setDescripcion(request.descripcion());
        taller.setCategoria(request.categoria());
        taller.setCupos(request.cupos());
        taller.setCuposDisponibles(request.cupos());
        taller.setFechaInicio(request.fechaInicio());
        taller.setFechaFin(request.fechaFin());
        taller.setLugar(request.lugar());
        taller.setActivo(true);
        Taller creado = tallerRepository.save(taller);
        eventos.publishEvent(EventoDominio.deTaller(TipoEvento.TALLER_PUBLICADO, creado));
        return creado;
    }

    @Transactional
    public Taller actualizar(Long id, TallerRequest request) {
        Taller taller = buscarPorId(id);
        taller.setNombre(request.nombre());
        taller.setDescripcion(request.descripcion());
        taller.setCategoria(request.categoria());
        taller.setCupos(request.cupos());
        taller.setFechaInicio(request.fechaInicio());
        taller.setFechaFin(request.fechaFin());
        taller.setLugar(request.lugar());
        return tallerRepository.save(taller);
    }

    @Transactional
    public void desactivar(Long id) {
        Taller taller = buscarPorId(id);
        taller.setActivo(false);
        tallerRepository.save(taller);
    }

    /**
     * EP5: refleja en el catálogo la demanda que calculó analitica-ms a partir
     * del streaming de solicitudes. Ignora estados más antiguos que el ya
     * aplicado (un reintento o un replay no "retrocede" el catálogo).
     *
     * @return true si el catálogo cambió
     */
    @Transactional
    public boolean actualizarDemanda(Long tallerId, String nivel, Integer ocupacionPct, Instant calculadoEn) {
        var encontrado = tallerRepository.findById(tallerId);
        if (encontrado.isEmpty()) {
            return false;
        }
        Taller taller = encontrado.get();
        if (taller.getDemandaActualizadaEn() != null && calculadoEn.isBefore(taller.getDemandaActualizadaEn())) {
            return false;
        }
        taller.setNivelDemanda(nivel);
        taller.setOcupacionPct(ocupacionPct);
        taller.setDemandaActualizadaEn(calculadoEn);
        tallerRepository.save(taller);
        return true;
    }
}
