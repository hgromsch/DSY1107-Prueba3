package cl.duoc.talleres360.analitica;

import cl.duoc.talleres360.analitica.config.SecurityConfig;
import cl.duoc.talleres360.analitica.controller.AnaliticaController;
import cl.duoc.talleres360.analitica.service.ConsultaAnaliticaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La API exige JWT con el scope analitica/read y valida los parámetros. */
@WebMvcTest(AnaliticaController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "security.cognito.allowed-client-id=test-client",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_test",
        "security.cors.allowed-origins=http://localhost:5173"
})
class AnaliticaControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private ConsultaAnaliticaService consulta;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void sinToken_401() throws Exception {
        mockMvc.perform(get("/api/analitica/talleres")).andExpect(status().isUnauthorized());
    }

    @Test
    void sinScope_403() throws Exception {
        mockMvc.perform(get("/api/analitica/talleres").with(jwt().authorities(() -> "SCOPE_talleres/read")))
                .andExpect(status().isForbidden());
    }

    @Test
    void conScope_200() throws Exception {
        when(consulta.talleres()).thenReturn(List.of());
        mockMvc.perform(get("/api/analitica/talleres").with(jwt().authorities(() -> "SCOPE_analitica/read")))
                .andExpect(status().isOk());
    }

    @Test
    void parametroFueraDeRango_400() throws Exception {
        mockMvc.perform(get("/api/analitica/actividad?minutos=0").with(jwt().authorities(() -> "SCOPE_analitica/read")))
                .andExpect(status().isBadRequest());
    }
}
