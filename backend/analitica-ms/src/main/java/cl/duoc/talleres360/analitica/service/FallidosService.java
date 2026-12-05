package cl.duoc.talleres360.analitica.service;

import cl.duoc.talleres360.analitica.model.EventoFallido;
import cl.duoc.talleres360.analitica.repository.EventoFallidoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FallidosService {

    private final EventoFallidoRepository repository;

    public FallidosService(EventoFallidoRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void registrar(String topicoDlt, String topicoOrigen, Integer particion, Long offset, String clave,
                          String tipoError, String mensajeError, String payload) {
        repository.save(new EventoFallido(topicoDlt, topicoOrigen, particion, offset, clave, tipoError,
                mensajeError, payload));
    }
}
