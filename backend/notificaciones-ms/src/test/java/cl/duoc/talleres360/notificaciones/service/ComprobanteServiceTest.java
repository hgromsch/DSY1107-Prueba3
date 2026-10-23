package cl.duoc.talleres360.notificaciones.service;

import cl.duoc.talleres360.notificaciones.evento.ComprobanteEmitido;
import cl.duoc.talleres360.notificaciones.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.notificaciones.model.Comprobante;
import cl.duoc.talleres360.notificaciones.repository.ComprobanteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ComprobanteServiceTest {

    private final ComprobanteRepository repository = mock(ComprobanteRepository.class);
    private final NotificacionService notificaciones = mock(NotificacionService.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
    private final ComprobanteService service = new ComprobanteService(repository, notificaciones, eventos);

    private final EventoMensaje orden = new EventoMensaje("evt-1", "SOLICITUD_APROBADA", Instant.now(),
            "talleres-ms", 15L, 1L, "Introducción a AWS", "sub-1", "p@duoc.cl", "a@duoc.cl", null, null);

    @Test
    void emite_conCodigoUnico_notificaYPublicaElEvento() {
        when(repository.findBySolicitudId(15L)).thenReturn(Optional.empty());
        when(repository.save(any(Comprobante.class))).thenAnswer(inv -> inv.getArgument(0));

        Comprobante c = service.emitir(orden);

        assertThat(c.getCodigo()).matches("T360-\\d{4}-000015");
        verify(notificaciones).notificarComprobante(eq("evt-1"), eq("sub-1"), eq("p@duoc.cl"), eq(c.getCodigo()), any());
        verify(eventos).publishEvent(any(ComprobanteEmitido.class));
    }

    @Test
    void ordenRepetida_devuelveElMismoComprobanteSinDuplicar() {
        Comprobante previo = new Comprobante();
        previo.setCodigo("T360-2026-000015");
        when(repository.findBySolicitudId(15L)).thenReturn(Optional.of(previo));

        assertThat(service.emitir(orden)).isSameAs(previo);
        verify(repository, never()).save(any());
        verifyNoInteractions(eventos, notificaciones);
    }
}
