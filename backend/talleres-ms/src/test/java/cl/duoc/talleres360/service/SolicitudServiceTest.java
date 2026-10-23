package cl.duoc.talleres360.service;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.exception.EstadoInvalidoException;
import cl.duoc.talleres360.model.EstadoSolicitud;
import cl.duoc.talleres360.model.SolicitudParticipacion;
import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.repository.SolicitudParticipacionRepository;
import cl.duoc.talleres360.repository.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SolicitudServiceTest {

    @Mock
    private SolicitudParticipacionRepository solicitudRepository;
    @Mock
    private TallerRepository tallerRepository;
    @Mock
    private ApplicationEventPublisher eventos;

    @InjectMocks
    private SolicitudService solicitudService;

    private Taller taller;

    @BeforeEach
    void setUp() {
        taller = new Taller();
        taller.setId(1L);
        taller.setNombre("Introducción a AWS");
        taller.setCupos(20);
        taller.setCuposDisponibles(5);
        taller.setActivo(true);
    }

    @Test
    void solicitar_creaSolicitudPendiente_siHayCuposYNoExisteVigente() {
        when(tallerRepository.findById(1L)).thenReturn(Optional.of(taller));
        when(solicitudRepository.existsByTallerIdAndSolicitanteSubAndEstadoIn(eq(1L), eq("sub-123"), any()))
                .thenReturn(false);
        when(solicitudRepository.save(any(SolicitudParticipacion.class))).thenAnswer(inv -> inv.getArgument(0));

        SolicitudParticipacion resultado = solicitudService.solicitar(1L, "sub-123", "persona@duoc.cl");

        assertThat(resultado.getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(resultado.getSolicitanteEmail()).isEqualTo("persona@duoc.cl");
        verify(solicitudRepository).save(any(SolicitudParticipacion.class));

        ArgumentCaptor<EventoDominio> evento = ArgumentCaptor.forClass(EventoDominio.class);
        verify(eventos).publishEvent(evento.capture());
        assertThat(evento.getValue().tipo()).isEqualTo(TipoEvento.SOLICITUD_CREADA);
        assertThat(evento.getValue().solicitanteSub()).isEqualTo("sub-123");
    }

    @Test
    void solicitar_rechaza_siYaExisteSolicitudVigente() {
        when(tallerRepository.findById(1L)).thenReturn(Optional.of(taller));
        when(solicitudRepository.existsByTallerIdAndSolicitanteSubAndEstadoIn(eq(1L), eq("sub-123"), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> solicitudService.solicitar(1L, "sub-123", "persona@duoc.cl"))
                .isInstanceOf(EstadoInvalidoException.class);
        verify(solicitudRepository, never()).save(any());
        // Una regla de negocio rechazada no debe anunciar nada por la cola.
        verifyNoInteractions(eventos);
    }

    @Test
    void solicitar_rechaza_siNoHayCupos() {
        taller.setCuposDisponibles(0);
        when(tallerRepository.findById(1L)).thenReturn(Optional.of(taller));

        assertThatThrownBy(() -> solicitudService.solicitar(1L, "sub-123", "persona@duoc.cl"))
                .isInstanceOf(EstadoInvalidoException.class);
    }

    @Test
    void aprobar_descuentaUnCupoYCambiaEstado() {
        SolicitudParticipacion solicitud = new SolicitudParticipacion();
        solicitud.setId(10L);
        solicitud.setTaller(taller);
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        when(solicitudRepository.findById(10L)).thenReturn(Optional.of(solicitud));
        when(solicitudRepository.save(any(SolicitudParticipacion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tallerRepository.save(any(Taller.class))).thenAnswer(inv -> inv.getArgument(0));

        SolicitudParticipacion resultado = solicitudService.aprobar(10L, "sub-aprobador", "aprobador@duoc.cl", "Bienvenido");

        assertThat(resultado.getEstado()).isEqualTo(EstadoSolicitud.APROBADA);
        assertThat(taller.getCuposDisponibles()).isEqualTo(4);
        assertThat(resultado.getAprobadorEmail()).isEqualTo("aprobador@duoc.cl");

        ArgumentCaptor<EventoDominio> evento = ArgumentCaptor.forClass(EventoDominio.class);
        verify(eventos).publishEvent(evento.capture());
        assertThat(evento.getValue().tipo()).isEqualTo(TipoEvento.SOLICITUD_APROBADA);
    }

    @Test
    void aprobar_rechaza_siLaSolicitudYaFueResuelta() {
        SolicitudParticipacion solicitud = new SolicitudParticipacion();
        solicitud.setId(10L);
        solicitud.setTaller(taller);
        solicitud.setEstado(EstadoSolicitud.RECHAZADA);
        when(solicitudRepository.findById(10L)).thenReturn(Optional.of(solicitud));

        assertThatThrownBy(() -> solicitudService.aprobar(10L, "sub", "a@duoc.cl", null))
                .isInstanceOf(EstadoInvalidoException.class);
    }
}
