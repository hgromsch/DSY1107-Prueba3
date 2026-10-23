package cl.duoc.talleres360.notificaciones.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * El backend nunca gestiona sesiones ni contraseñas: toda la identidad del
 * usuario autenticado viene de los claims ya validados por Spring Security.
 */
public final class UsuarioAutenticado {

    private UsuarioAutenticado() {
    }

    public static String sub(JwtAuthenticationToken auth) {
        return jwt(auth).getSubject();
    }

    public static String email(JwtAuthenticationToken auth) {
        Jwt jwt = jwt(auth);
        String email = jwt.getClaimAsString("email");
        // El access token no siempre trae "email" (solo el id token, según el scope
        // "email"). Se usa "username" de Cognito como respaldo para no romper el flujo.
        return email != null ? email : jwt.getClaimAsString("username");
    }

    private static Jwt jwt(JwtAuthenticationToken auth) {
        return (Jwt) auth.getPrincipal();
    }
}
