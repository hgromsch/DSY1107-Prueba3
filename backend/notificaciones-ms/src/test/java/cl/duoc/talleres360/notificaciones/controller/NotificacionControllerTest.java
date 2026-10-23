package cl.duoc.talleres360.notificaciones.controller;

import cl.duoc.talleres360.notificaciones.config.SecurityConfig;
import cl.duoc.talleres360.notificaciones.service.ComprobanteService;
import cl.duoc.talleres360.notificaciones.service.NotificacionService;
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

@WebMvcTest(NotificacionController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "security.cognito.allowed-client-id=test-client",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_test",
        "security.cors.allowed-origins=http://localhost:5173"
})
class NotificacionControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private NotificacionService notificacionService;
    @MockBean
    private ComprobanteService comprobanteService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void sinToken_401() throws Exception {
        mockMvc.perform(get("/api/notificaciones/mias")).andExpect(status().isUnauthorized());
    }

    @Test
    void conScopeNotificacionesRead_200() throws Exception {
        when(notificacionService.deUsuario("sub-1")).thenReturn(List.of());
        mockMvc.perform(get("/api/notificaciones/mias")
                        .with(jwt().jwt(j -> j.subject("sub-1")).authorities(() -> "SCOPE_notificaciones/read")))
                .andExpect(status().isOk());
    }

    @Test
    void conOtroScope_403() throws Exception {
        mockMvc.perform(get("/api/comprobantes/mios").with(jwt().authorities(() -> "SCOPE_talleres/read")))
                .andExpect(status().isForbidden());
    }
}
