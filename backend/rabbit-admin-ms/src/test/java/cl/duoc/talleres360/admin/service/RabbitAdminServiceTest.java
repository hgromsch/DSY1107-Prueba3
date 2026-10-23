package cl.duoc.talleres360.admin.service;

import cl.duoc.talleres360.admin.cliente.RabbitManagementClient;
import cl.duoc.talleres360.admin.config.MensajeriaProperties;
import cl.duoc.talleres360.admin.config.MensajeriaProperties.*;
import cl.duoc.talleres360.admin.dto.CrearColaRequest;
import cl.duoc.talleres360.admin.dto.TipoCola;
import cl.duoc.talleres360.admin.exception.RecursoDuplicadoException;
import cl.duoc.talleres360.admin.exception.RecursoNoEncontradoException;
import cl.duoc.talleres360.admin.exception.RecursoProtegidoException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RabbitAdminServiceTest {

    private final RabbitAdmin rabbitAdmin = mock(RabbitAdmin.class);
    private final RabbitManagementClient management = mock(RabbitManagementClient.class);
    private final MensajeriaProperties props = new MensajeriaProperties(
            new Management("http://localhost:15672", "admin", "admin123"),
            new Exchanges("talleres360.dlx"), new RoutingKeys("no-enrutable"),
            new Colas(new ColaSimple("talleres360.no-enrutables.dlq")),
            List.of("talleres360.auditoria", "talleres360.eventos"),
            new Politica(500, 604800000L, 10000));
    private final RabbitAdminService service = new RabbitAdminService(
            rabbitAdmin, mock(RabbitTemplate.class), management, props, new ObjectMapper());

    @Test
    void crearColaQuorumConDlq_declaraDlqBindingYColaConArgumentos() {
        when(management.existeExchange("talleres360.dlx")).thenReturn(true);

        var resultado = service.crearCola(new CrearColaRequest(
                "pagos", TipoCola.QUORUM, true, null, null, 3, true, "talleres360.dlx"));

        ArgumentCaptor<Queue> colas = ArgumentCaptor.forClass(Queue.class);
        verify(rabbitAdmin, times(2)).declareQueue(colas.capture());
        Queue dlq = colas.getAllValues().get(0);
        Queue principal = colas.getAllValues().get(1);
        assertThat(dlq.getName()).isEqualTo("pagos.dlq");
        assertThat(principal.getArguments())
                .containsEntry("x-queue-type", "quorum")
                .containsEntry("x-delivery-limit", 3)
                .containsEntry("x-dead-letter-exchange", "talleres360.dlx")
                .containsEntry("x-dead-letter-routing-key", "pagos");

        ArgumentCaptor<Binding> binding = ArgumentCaptor.forClass(Binding.class);
        verify(rabbitAdmin).declareBinding(binding.capture());
        assertThat(binding.getValue().getExchange()).isEqualTo("talleres360.dlx");
        assertThat(binding.getValue().getDestination()).isEqualTo("pagos.dlq");
        assertThat(resultado.recursos()).containsExactly("pagos", "pagos.dlq");
    }

    @Test
    void crearColaQueYaExiste_409() {
        when(rabbitAdmin.getQueueProperties("pagos")).thenReturn(new Properties());

        assertThatThrownBy(() -> service.crearCola(new CrearColaRequest(
                "pagos", TipoCola.CLASSIC, true, null, null, null, false, null)))
                .isInstanceOf(RecursoDuplicadoException.class);
        verify(rabbitAdmin, never()).declareQueue(any());
    }

    @Test
    void dlqConExchangeInexistente_404() {
        when(management.existeExchange(anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.crearCola(new CrearColaRequest(
                "pagos", TipoCola.QUORUM, true, null, null, null, true, "no.existe")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void eliminarColaProtegida_noLlegaARabbit() {
        assertThatThrownBy(() -> service.eliminarCola("talleres360.auditoria", false))
                .isInstanceOf(RecursoProtegidoException.class);
        verify(rabbitAdmin, never()).deleteQueue(anyString(), anyBoolean(), anyBoolean());
    }

    @Test
    void eliminarExchangeProtegido_noLlegaARabbit() {
        assertThatThrownBy(() -> service.eliminarExchange("talleres360.eventos"))
                .isInstanceOf(RecursoProtegidoException.class);
        verify(rabbitAdmin, never()).deleteExchange(anyString());
    }

    @Test
    void reprocesarUnaColaQueNoEsDlq_400() {
        assertThatThrownBy(() -> service.reprocesarDlq("talleres360.auditoria"))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
