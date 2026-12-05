package cl.duoc.talleres360.mensajeria;

import cl.duoc.talleres360.evento.EventoDominio;
import cl.duoc.talleres360.evento.TipoEvento;
import cl.duoc.talleres360.mensajeria.mensaje.EventoMensaje;
import cl.duoc.talleres360.mensajeria.productor.PublicadorEventos;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PublicadorEventosTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final PublicadorEventos publicador = new PublicadorEventos(rabbitTemplate, MensajeriaTestData.propiedades());

    private EventoDominio evento(TipoEvento tipo) {
        return new EventoDominio("evt-1", tipo, Instant.now(), 10L, 1L, "Introducción a AWS",
                "sub-1", "persona@duoc.cl", null, null,
                "Cloud", 20, 19, "PENDIENTE", Instant.now());
    }

    @Test
    void solicitudCreada_vaAlTopicConSuRoutingKey() {
        publicador.alOcurrir(evento(TipoEvento.SOLICITUD_CREADA));

        verify(rabbitTemplate).convertAndSend(eq("talleres360.eventos"), eq("solicitud.creada"),
                any(EventoMensaje.class), any(MessagePostProcessor.class), any(CorrelationData.class));
        verifyNoMoreInteractions(rabbitTemplate);
    }

    @Test
    void solicitudAprobada_ademasOrdenaElComprobantePorElExchangeDirect() {
        publicador.alOcurrir(evento(TipoEvento.SOLICITUD_APROBADA));

        verify(rabbitTemplate).convertAndSend(eq("talleres360.eventos"), eq("solicitud.aprobada"),
                any(EventoMensaje.class), any(MessagePostProcessor.class), any(CorrelationData.class));
        verify(rabbitTemplate).convertAndSend(eq("talleres360.documentos"), eq("comprobante.inscripcion"),
                any(EventoMensaje.class), any(MessagePostProcessor.class), any(CorrelationData.class));
    }

    @Test
    void siElBrokerNoResponde_noPropagaElError() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class),
                        any(MessagePostProcessor.class), any(CorrelationData.class));

        assertThatCode(() -> publicador.alOcurrir(evento(TipoEvento.SOLICITUD_RECHAZADA)))
                .doesNotThrowAnyException();
    }
}
