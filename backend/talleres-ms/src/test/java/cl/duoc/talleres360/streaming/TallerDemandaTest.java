package cl.duoc.talleres360.streaming;

import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.repository.TallerRepository;
import cl.duoc.talleres360.service.TallerService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/** Un estado de ocupación más antiguo que el aplicado (reintento, replay) no retrocede el catálogo. */
class TallerDemandaTest {

    private final TallerRepository repo = mock(TallerRepository.class);
    private final TallerService service = new TallerService(repo, mock(ApplicationEventPublisher.class));

    @Test
    void aplicaElEstadoNuevoEIgnoraElAntiguo() {
        Taller taller = new Taller();
        taller.setId(7L);
        when(repo.findById(7L)).thenReturn(Optional.of(taller));
        Instant ahora = Instant.now();

        assertThat(service.actualizarDemanda(7L, "ALTA", 85, ahora)).isTrue();
        assertThat(taller.getNivelDemanda()).isEqualTo("ALTA");

        assertThat(service.actualizarDemanda(7L, "BAJA", 10, ahora.minusSeconds(60))).isFalse();
        assertThat(taller.getNivelDemanda()).isEqualTo("ALTA");
        assertThat(taller.getOcupacionPct()).isEqualTo(85);
    }

    @Test
    void tallerInexistente_noFalla() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThat(service.actualizarDemanda(99L, "ALTA", 85, Instant.now())).isFalse();
    }
}
