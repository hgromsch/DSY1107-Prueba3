package cl.duoc.talleres360.streaming;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.streaming.config.StreamingProperties;
import cl.duoc.talleres360.streaming.evento.SolicitudEventoDTO;
import cl.duoc.talleres360.streaming.productor.PublicadorStreaming;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** El productor arma el DTO del contrato, usa el tópico configurado y la clave tallerId. */
class PublicadorStreamingTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, SolicitudEventoDTO> kafka = mock(KafkaTemplate.class);
    private final PublicadorStreaming publicador = new PublicadorStreaming(kafka, StreamingTestData.propiedades());

    private static EventoDominio evento(TipoEvento tipo) {
        return new EventoDominio("evt-1", tipo, Instant.parse("2026-12-05T10:00:00Z"), 10L, 7L, "Kafka para todos",
                "sub-1", "persona@duoc.cl", null, "comentario privado",
                "Cloud", 20, 19, "PENDIENTE", Instant.parse("2026-12-05T09:59:00Z"));
    }

    @Test
    void publicaEnElTopicoDeSolicitudesConClaveTallerId() {
        when(kafka.send(anyString(), anyString(), any())).thenReturn(new CompletableFuture<>());

        publicador.alOcurrir(evento(TipoEvento.SOLICITUD_CREADA));

        ArgumentCaptor<SolicitudEventoDTO> dto = ArgumentCaptor.forClass(SolicitudEventoDTO.class);
        verify(kafka).send(eq("talleres360.solicitudes.eventos"), eq("7"), dto.capture());
        SolicitudEventoDTO enviado = dto.getValue();
        assertThat(enviado.eventoId()).isEqualTo("evt-1");
        assertThat(enviado.tipo()).isEqualTo("SOLICITUD_CREADA");
        assertThat(enviado.version()).isEqualTo(1);
        assertThat(enviado.cuposTotales()).isEqualTo(20);
        assertThat(enviado.cuposDisponibles()).isEqualTo(19);
        assertThat(enviado.origen()).isEqualTo("talleres-ms");
    }

    @Test
    void elContratoNoLlevaDatosPersonales() {
        when(kafka.send(anyString(), anyString(), any())).thenReturn(new CompletableFuture<>());
        publicador.alOcurrir(evento(TipoEvento.SOLICITUD_APROBADA));

        ArgumentCaptor<SolicitudEventoDTO> dto = ArgumentCaptor.forClass(SolicitudEventoDTO.class);
        verify(kafka).send(anyString(), anyString(), dto.capture());
        assertThat(dto.getValue().toString()).doesNotContain("persona@duoc.cl").doesNotContain("comentario privado");
    }

    @Test
    void siKafkaNoRespondeNoPropagaElError() {
        when(kafka.send(anyString(), anyString(), any())).thenThrow(new org.apache.kafka.common.errors.TimeoutException("sin brokers"));
        assertThatCode(() -> publicador.alOcurrir(evento(TipoEvento.SOLICITUD_CREADA))).doesNotThrowAnyException();
    }

    @Test
    void unEnvioFallidoAsincronoSoloSeRegistra() {
        when(kafka.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker caído")));
        assertThatCode(() -> publicador.alOcurrir(evento(TipoEvento.SOLICITUD_RECHAZADA))).doesNotThrowAnyException();
    }

    static final class StreamingTestData {
        static StreamingProperties propiedades() {
            return new StreamingProperties(
                    new StreamingProperties.Topicos("talleres360.solicitudes.eventos", "talleres360.ocupacion.talleres"),
                    new StreamingProperties.Grupos("talleres360-catalogo"),
                    new StreamingProperties.Reintentos(3, 1000, 2.0, 4000));
        }
    }
}
