package cl.duoc.talleres360.streaming;

import cl.duoc.talleres360.service.TallerService;
import cl.duoc.talleres360.streaming.consumidor.EventoInvalidoException;
import cl.duoc.talleres360.streaming.consumidor.OcupacionListener;
import cl.duoc.talleres360.streaming.consumidor.ValidadorEventos;
import cl.duoc.talleres360.streaming.evento.OcupacionTallerDTO;
import jakarta.validation.Validation;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** El consumidor valida el payload y delega en el dominio; lo inválido no llega al servicio. */
class OcupacionListenerTest {

    private final TallerService tallerService = mock(TallerService.class);
    private final OcupacionListener listener = new OcupacionListener(
            new ValidadorEventos(Validation.buildDefaultValidatorFactory().getValidator()), tallerService);

    private static ConsumerRecord<String, OcupacionTallerDTO> registro(OcupacionTallerDTO dto) {
        return new ConsumerRecord<>("talleres360.ocupacion.talleres", 1, 42L, "7", dto);
    }

    @Test
    void eventoValido_actualizaLaDemandaDelTaller() {
        Instant t = Instant.now();
        var dto = new OcupacionTallerDTO("ocupacion:evt-1", 1, "evt-1", 7L, "Kafka", 10, 2, 3, 80, 110,
                "ALTA", "MEDIA", t);
        when(tallerService.actualizarDemanda(7L, "ALTA", 80, t)).thenReturn(true);

        listener.recibir(registro(dto));

        verify(tallerService).actualizarDemanda(7L, "ALTA", 80, t);
    }

    @Test
    void eventoConNivelDesconocido_esInvalidoYNoTocaElDominio() {
        var dto = new OcupacionTallerDTO("ocupacion:evt-1", 1, "evt-1", 7L, "Kafka", 10, 2, 3, 80, 110,
                "ALTISIMA", null, Instant.now());

        assertThatThrownBy(() -> listener.recibir(registro(dto)))
                .isInstanceOf(EventoInvalidoException.class)
                .hasMessageContaining("nivelDemanda");
        verify(tallerService, never()).actualizarDemanda(any(), any(), any(), any());
    }

    @Test
    void payloadNulo_esInvalido() {
        assertThatThrownBy(() -> listener.recibir(registro(null))).isInstanceOf(EventoInvalidoException.class);
    }
}
