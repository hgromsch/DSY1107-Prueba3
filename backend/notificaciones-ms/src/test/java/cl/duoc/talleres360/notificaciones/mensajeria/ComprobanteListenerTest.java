package cl.duoc.talleres360.notificaciones.mensajeria;

import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.LectorEventos;
import cl.duoc.talleres360.notificaciones.mensajeria.consumidor.comprobante.ComprobanteListener;
import cl.duoc.talleres360.notificaciones.service.ComprobanteService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.transaction.CannotCreateTransactionException;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ComprobanteListenerTest {

    private final ComprobanteService comprobanteService = mock(ComprobanteService.class);
    private final Channel canal = mock(Channel.class);
    private final ComprobanteListener listener = new ComprobanteListener(
            new LectorEventos(new ObjectMapper().registerModule(new JavaTimeModule())), comprobanteService);

    private Message mensaje(String cuerpo) {
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(7L);
        props.setConsumerQueue("talleres360.comprobantes");
        return new Message(cuerpo.getBytes(StandardCharsets.UTF_8), props);
    }

    private static final String ORDEN_OK = """
            {"eventoId":"evt-9","tipo":"SOLICITUD_APROBADA","solicitudId":15,"tallerId":1,
             "tallerNombre":"AWS","solicitanteSub":"sub-1","solicitanteEmail":"p@duoc.cl"}""";

    @Test
    void ordenValida_emiteComprobanteYHaceAck() throws Exception {
        listener.recibir(mensaje(ORDEN_OK), canal);

        verify(comprobanteService).emitir(argThat(e -> e.solicitudId() == 15L));
        verify(canal).basicAck(7L, false);
    }

    @Test
    void ordenSinSolicitud_vaDirectoALaDlq() throws Exception {
        listener.recibir(mensaje("{\"eventoId\":\"evt-9\",\"tipo\":\"SOLICITUD_APROBADA\"}"), canal);

        verify(canal).basicNack(7L, false, false);
        verifyNoInteractions(comprobanteService);
    }

    @Test
    void sinConexionALaBase_seReencolaParaReintentar() throws Exception {
        doThrow(new CannotCreateTransactionException("RDS no responde")).when(comprobanteService).emitir(any());

        listener.recibir(mensaje(ORDEN_OK), canal);

        verify(canal).basicNack(7L, false, true);
    }

    @Test
    void errorInesperado_noSeReencolaParaEvitarUnBucle() throws Exception {
        doThrow(new IllegalStateException("bug")).when(comprobanteService).emitir(any());

        listener.recibir(mensaje(ORDEN_OK), canal);

        verify(canal).basicNack(7L, false, false);
    }
}
