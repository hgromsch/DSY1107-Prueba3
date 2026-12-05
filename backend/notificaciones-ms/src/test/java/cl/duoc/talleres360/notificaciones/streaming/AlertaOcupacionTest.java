package cl.duoc.talleres360.notificaciones.streaming;

import cl.duoc.talleres360.notificaciones.model.Notificacion;
import cl.duoc.talleres360.notificaciones.repository.NotificacionRepository;
import cl.duoc.talleres360.notificaciones.service.NotificacionService;
import cl.duoc.talleres360.notificaciones.streaming.consumidor.EventoInvalidoException;
import cl.duoc.talleres360.notificaciones.streaming.consumidor.OcupacionListener;
import cl.duoc.talleres360.notificaciones.streaming.consumidor.ValidadorEventos;
import cl.duoc.talleres360.notificaciones.streaming.evento.OcupacionTallerDTO;
import jakarta.validation.Validation;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Solo la SUBIDA a ALTA o AGOTADO genera alerta; lo demás se ignora y lo inválido va al DLT. */
class AlertaOcupacionTest {

    private final NotificacionRepository repo = mock(NotificacionRepository.class);
    private final NotificacionService service = new NotificacionService(repo);
    private final OcupacionListener listener = new OcupacionListener(
            new ValidadorEventos(Validation.buildDefaultValidatorFactory().getValidator()), service);

    private static ConsumerRecord<String, OcupacionTallerDTO> registro(String anterior, String actual) {
        var dto = new OcupacionTallerDTO("ocupacion:evt-" + actual, 1, "evt-" + actual, 7L, "Kafka para todos",
                10, 2, 4, 80, 120, actual, anterior, Instant.now());
        return new ConsumerRecord<>("talleres360.ocupacion.talleres", 0, 5L, "7", dto);
    }

    @Test
    void subirADemandaAlta_creaAlertaParaLosAprobadores() {
        listener.recibir(registro("MEDIA", "ALTA"));

        ArgumentCaptor<Notificacion> n = ArgumentCaptor.forClass(Notificacion.class);
        verify(repo).save(n.capture());
        assertThat(n.getValue().getDestinatarioSub()).isEqualTo(NotificacionService.DESTINO_APROBADORES);
        assertThat(n.getValue().getTipo()).isEqualTo("OCUPACION_ALTA");
        assertThat(n.getValue().getMensaje()).contains("120%").contains("4 solicitudes pendientes");
    }

    @Test
    void agotarse_creaAlerta() {
        listener.recibir(registro("ALTA", "AGOTADO"));
        verify(repo).save(any());
    }

    @Test
    void sinCambioDeNivel_oBajada_noAlerta() {
        listener.recibir(registro("ALTA", "ALTA"));
        listener.recibir(registro("ALTA", "MEDIA"));
        verify(repo, never()).save(any());
    }

    @Test
    void alertaRepetida_seDeduplica() {
        when(repo.existsByEventoId("ocupacion:evt-ALTA")).thenReturn(true);
        listener.recibir(registro("MEDIA", "ALTA"));
        verify(repo, never()).save(any());
    }

    @Test
    void eventoInvalido_lanzaExcepcionNoReintentable() {
        var dto = new OcupacionTallerDTO("", 1, "evt", 7L, "Kafka", 10, 2, 4, 180, 120, "ALTA", "MEDIA", Instant.now());
        assertThatThrownBy(() -> listener.recibir(new ConsumerRecord<>("t", 0, 0L, "7", dto)))
                .isInstanceOf(EventoInvalidoException.class)
                .hasMessageContaining("ocupacionPct").hasMessageContaining("eventoId");
    }
}
