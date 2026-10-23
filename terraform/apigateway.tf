# API Manager (HTTP API) que se interpone entre el front y los 3
# microservicios en ECS. Cada ruta valida el JWT con el authorizer y exige el scope de la
# tabla local.rutas_api — la misma doble puerta que valida el propio
# backend (ver SecurityConfig.java), pero aquí a nivel de borde.
resource "aws_apigatewayv2_api" "api" {
  name          = "talleres360-api-${var.estudiante}"
  protocol_type = "HTTP"

  cors_configuration {
    allow_origins = [local.origen_local, local.origen_amplify]
    allow_methods = ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"]
    allow_headers = ["authorization", "content-type"]
    max_age       = 300
  }
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.api.id
  name        = "$default"
  auto_deploy = true
}

# El authorizer valida firma (JWKS), issuer y client_id (el "audience" que
# entiende Cognito). No conoce los scopes: eso lo revisa cada ruta.
resource "aws_apigatewayv2_authorizer" "cognito" {
  api_id          = aws_apigatewayv2_api.api.id
  name            = "cognito-jwt"
  authorizer_type = "JWT"

  jwt_configuration {
    issuer   = "https://cognito-idp.${var.aws_region}.amazonaws.com/${aws_cognito_user_pool.pool.id}"
    audience = [aws_cognito_user_pool_client.spa.id]
  }

  identity_sources = ["$request.header.Authorization"]
}

# Una integración y una ruta por cada fila de local.rutas_api: agregar una
# operación es agregar una entrada al mapa, nunca lógica nueva aquí.
resource "aws_apigatewayv2_integration" "backend" {
  for_each = local.rutas_api

  api_id             = aws_apigatewayv2_api.api.id
  integration_type   = "HTTP_PROXY"
  integration_method = split(" ", each.key)[0]
  # Cada ruta apunta al puerto de SU microservicio (talleres 8080,
  # notificaciones 8081, rabbit-admin 8082).
  integration_uri        = "http://${local.backend_ip_inicial}:${local.microservicios[each.value.servicio].puerto}${each.value.path}"
  payload_format_version = "1.0"

  # El script publicar-ecs.sh reapunta esto a la IP de la task recién
  # desplegada; sin ignore_changes, el siguiente apply lo revertiría.
  lifecycle {
    ignore_changes = [integration_uri]
  }
}

resource "aws_apigatewayv2_route" "backend" {
  for_each = local.rutas_api

  api_id    = aws_apigatewayv2_api.api.id
  route_key = each.key
  target    = "integrations/${aws_apigatewayv2_integration.backend[each.key].id}"

  authorization_type   = "JWT"
  authorizer_id        = aws_apigatewayv2_authorizer.cognito.id
  authorization_scopes = [each.value.scope]
}
