package cl.duoc.talleres360.mensajeria;

import cl.duoc.talleres360.mensajeria.consumidor.LectorEventos;
import cl.duoc.talleres360.mensajeria.consumidor.auditoria.AuditoriaListener;
import cl.duoc.talleres360.service.AuditoriaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.dao.QueryTimeoutException;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Verifica las tres rutas de confirmación de ConsumidorConAck sobre un consumidor real. */
class AuditoriaListenerTest {

    private final AuditoriaService auditoriaService = mock(AuditoriaService.class);
    private final Channel canal = mock(Channel.class);
    private final AuditoriaListener listener = new AuditoriaListener(
            new LectorEventos(new ObjectMapper().registerModule(new JavaTimeModule())), auditoriaService);

    private Message mensaje(String cuerpo) {
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(42L);
        props.setMessageId("evt-1");
        props.setConsumerQueue("talleres360.auditoria");
        props.setReceivedExchange("talleres360.eventos");
        props.setReceivedRoutingKey("solicitud.creada");
        return new Message(cuerpo.getBytes(StandardCharsets.UTF_8), props);
    }

    private static final String EVENTO_OK = """
            {"eventoId":"evt-1","tipo":"SOLICITUD_CREADA","ocurridoEn":"2026-10-23T12:00:00Z",
             "origen":"talleres-ms","solicitudId":10,"tallerId":1,"tallerNombre":"AWS"}""";

    @Test
    void mensajeValido_seRegistraYSeConfirmaConAck() throws Exception {
        listener.recibir(mensaje(EVENTO_OK), canal);

        verify(auditoriaService).registrar(any(), eq("talleres360.eventos"), eq("solicitud.creada"), anyString());
        verify(canal).basicAck(42L, false);
        verify(canal, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test
    void jsonInvalido_esNoRecuperable_nackSinReencolar_vaALaDlq() throws Exception {
        listener.recibir(mensaje("esto no es json"), canal);

        verify(canal).basicNack(42L, false, false);
        verify(canal, never()).basicAck(anyLong(), anyBoolean());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void eventoSinTipo_esNoRecuperable() throws Exception {
        listener.recibir(mensaje("{\"eventoId\":\"evt-1\"}"), canal);

        verify(canal).basicNack(42L, false, false);
    }

    @Test
    void baseDeDatosTemporalmenteCaida_esRecuperable_nackConReencolado() throws Exception {
        doThrow(new QueryTimeoutException("timeout")).when(auditoriaService)
                .registrar(any(), anyString(), anyString(), anyString());

        listener.recibir(mensaje(EVENTO_OK), canal);

        verify(canal).basicNack(42L, false, true);
        verify(canal, never()).basicAck(anyLong(), anyBoolean());
    }
}
