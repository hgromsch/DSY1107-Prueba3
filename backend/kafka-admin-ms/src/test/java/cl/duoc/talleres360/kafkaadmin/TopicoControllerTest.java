package cl.duoc.talleres360.kafkaadmin;

import cl.duoc.talleres360.kafkaadmin.config.SecurityConfig;
import cl.duoc.talleres360.kafkaadmin.controller.TopicoController;
import cl.duoc.talleres360.kafkaadmin.dto.KafkaDtos.ResultadoOperacion;
import cl.duoc.talleres360.kafkaadmin.exception.RecursoProtegidoException;
import cl.duoc.talleres360.kafkaadmin.service.MensajeService;
import cl.duoc.talleres360.kafkaadmin.service.TopicoService;
import org.apache.kafka.common.errors.TopicExistsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrato REST: seguridad por scope, validación de entrada y traducción de errores de Kafka. */
@WebMvcTest(TopicoController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "security.cognito.allowed-client-id=test-client",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_test",
        "security.cors.allowed-origins=http://localhost:5173"
})
class TopicoControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private TopicoService topicos;
    @MockBean
    private MensajeService mensajes;
    @MockBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor admin() {
        return jwt().authorities(() -> "SCOPE_streaming/admin");
    }

    @Test
    void sinScopeDeStreaming_403() throws Exception {
        mockMvc.perform(get("/api/kafka/topicos").with(jwt().authorities(() -> "SCOPE_mensajeria/admin")))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearValido_201() throws Exception {
        when(topicos.crear(any())).thenReturn(new ResultadoOperacion("CREAR_TOPICO", "demo.topico", List.of()));
        mockMvc.perform(post("/api/kafka/topicos").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"demo.topico\",\"particiones\":3,\"replicas\":3,"
                                + "\"configuracion\":{\"retention.ms\":\"3600000\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.operacion").value("CREAR_TOPICO"));
    }

    @Test
    void crearConNombreInvalidoOReplicasDeMas_400() throws Exception {
        mockMvc.perform(post("/api/kafka/topicos").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"con espacios!\",\"particiones\":0,\"replicas\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.length()").value(3));
        verify(topicos, never()).crear(any());
    }

    @Test
    void crearDuplicado_409() throws Exception {
        when(topicos.crear(any())).thenThrow(new TopicExistsException("Topic 'demo' already exists."));
        mockMvc.perform(post("/api/kafka/topicos").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"demo\",\"particiones\":1,\"replicas\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarTopicoDelSistema_409() throws Exception {
        when(topicos.eliminar("talleres360.solicitudes.eventos"))
                .thenThrow(new RecursoProtegidoException("talleres360.solicitudes.eventos"));
        mockMvc.perform(delete("/api/kafka/topicos/talleres360.solicitudes.eventos").with(admin()))
                .andExpect(status().isConflict());
    }
}
