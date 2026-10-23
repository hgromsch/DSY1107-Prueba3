package cl.duoc.talleres360.controller;

import cl.duoc.talleres360.config.SecurityConfig;
import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.service.TallerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Prueba de la doble puerta del backend: sin token responde 401, con el
 * scope correcto responde 200, y sin el scope exigido responde 403 — el
 * mismo contrato que valida el API Gateway (guía 1.3.11).
 */
@WebMvcTest(TallerController.class)
@org.springframework.context.annotation.Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "security.cognito.allowed-client-id=test-client",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_test",
        "security.cors.allowed-origins=http://localhost:5173"
})
class TallerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TallerService tallerService;

    // Se reemplaza el decoder real: en el test no hay red hacia Cognito.
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void listar_sinToken_responde401() throws Exception {
        mockMvc.perform(get("/api/talleres"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listar_conScopeTalleresRead_responde200() throws Exception {
        Taller taller = new Taller();
        taller.setId(1L);
        taller.setNombre("Introducción a AWS");
        taller.setCupos(20);
        taller.setCuposDisponibles(20);
        taller.setActivo(true);
        when(tallerService.listarActivos()).thenReturn(List.of(taller));

        mockMvc.perform(get("/api/talleres").with(jwt().authorities(() -> "SCOPE_talleres/read")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Introducción a AWS"));
    }

    @Test
    void listar_conTokenPeroSinScope_responde403() throws Exception {
        mockMvc.perform(get("/api/talleres").with(jwt().authorities(() -> "SCOPE_solicitudes/create")))
                .andExpect(status().isForbidden());
    }
}
