package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.config.SecurityConfig;
import cl.duoc.talleres360.admin.dto.ResultadoOperacion;
import cl.duoc.talleres360.admin.exception.RecursoProtegidoException;
import cl.duoc.talleres360.admin.service.RabbitAdminService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrato REST del administrador: validación de entrada, seguridad y códigos HTTP. */
@WebMvcTest(ColaController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "security.cognito.allowed-client-id=test-client",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_test",
        "security.cors.allowed-origins=http://localhost:5173"
})
class ColaControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private RabbitAdminService adminService;
    @MockBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor admin() {
        return jwt().authorities(() -> "SCOPE_mensajeria/admin");
    }

    private org.springframework.test.web.servlet.ResultActions crear(String json) throws Exception {
        return mockMvc.perform(post("/api/admin/queues").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void sinToken_401_yConOtroScope_403() throws Exception {
        mockMvc.perform(get("/api/admin/queues")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/queues").with(jwt().authorities(() -> "SCOPE_talleres/read")))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearColaValida_201ConLocation() throws Exception {
        when(adminService.crearCola(any())).thenReturn(ResultadoOperacion.de("COLA_CREADA", "ok", "demo.cola"));

        crear("""
                {"nombre":"demo.cola","tipo":"QUORUM","maxEntregas":3,"conDlq":true,"deadLetterExchange":"talleres360.dlx"}""")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/admin/queues/demo.cola"));
    }

    @Test
    void nombreVacio_400SinLlamarAlServicio() throws Exception {
        crear("{\"nombre\":\"\",\"tipo\":\"CLASSIC\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value(org.hamcrest.Matchers.startsWith("nombre:")));
        verifyNoInteractions(adminService);
    }

    @Test
    void nombreConEspaciosOPrefijoReservado_400() throws Exception {
        crear("{\"nombre\":\"mi cola\",\"tipo\":\"CLASSIC\"}").andExpect(status().isBadRequest());
        crear("{\"nombre\":\"amq.hackeo\",\"tipo\":\"CLASSIC\"}").andExpect(status().isBadRequest());
        verifyNoInteractions(adminService);
    }

    @Test
    void tipoInexistente_400() throws Exception {
        crear("{\"nombre\":\"demo\",\"tipo\":\"SUPERCOLA\"}").andExpect(status().isBadRequest());
    }

    @Test
    void configuracionesInvalidas_400() throws Exception {
        // quorum no durable
        crear("{\"nombre\":\"demo\",\"tipo\":\"QUORUM\",\"durable\":false}").andExpect(status().isBadRequest());
        // delivery limit en cola classic
        crear("{\"nombre\":\"demo\",\"tipo\":\"CLASSIC\",\"maxEntregas\":3}").andExpect(status().isBadRequest());
        // DLQ sin dead-letter exchange
        crear("{\"nombre\":\"demo\",\"tipo\":\"QUORUM\",\"conDlq\":true}").andExpect(status().isBadRequest());
        // TTL negativo
        crear("{\"nombre\":\"demo\",\"tipo\":\"CLASSIC\",\"ttlMs\":-5}").andExpect(status().isBadRequest());
        verifyNoInteractions(adminService);
    }

    @Test
    void eliminarColaProtegida_409() throws Exception {
        when(adminService.eliminarCola("talleres360.auditoria", false))
                .thenThrow(new RecursoProtegidoException("talleres360.auditoria"));

        mockMvc.perform(delete("/api/admin/queues/talleres360.auditoria").with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarConNombreInvalidoEnLaRuta_400() throws Exception {
        mockMvc.perform(delete("/api/admin/queues/amq.rabbitmq.trace").with(admin()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(adminService);
    }
}
