package cl.duoc.talleres360.notificaciones.config;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Los access tokens de Cognito no traen "aud": traen "client_id". Este
 * validador reemplaza al audience validator estándar de OAuth2 para que el
 * backend rechace tokens emitidos para una app cliente distinta a la SPA.
 */
public class CognitoClientIdValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error ERROR = new OAuth2Error(
            "invalid_token", "El token no fue emitido para este cliente (client_id)", null);

    private final String clientIdEsperado;

    public CognitoClientIdValidator(String clientIdEsperado) {
        this.clientIdEsperado = clientIdEsperado;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String clientId = token.getClaimAsString("client_id");
        if (clientId == null) {
            // El id token trae "aud" en lugar de "client_id": se acepta como respaldo.
            clientId = token.getAudience() != null && !token.getAudience().isEmpty()
                    ? token.getAudience().get(0)
                    : null;
        }
        if (clientIdEsperado.equals(clientId)) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(ERROR);
    }
}
