# El user pool es el "tenant": el directorio de usuarios y, a la vez, el
# servidor de autorización que emite los tokens (guía 1.2.3b).
resource "aws_cognito_user_pool" "pool" {
  name = "dsy1107-talleres360-${var.estudiante}"

  username_attributes      = ["email"]
  auto_verified_attributes = ["email"]

  password_policy {
    minimum_length    = 8
    require_lowercase = true
    require_uppercase = true
    require_numbers   = true
    require_symbols   = false
  }

  admin_create_user_config {
    allow_admin_create_user_only = true
  }

  # ESSENTIALS es obligatorio para poder usar el trigger Pre Token Generation
  # V2_0, que es el único que permite modificar el "scope" del access token
  # (guía 1.3.11).
  user_pool_tier = "ESSENTIALS"

  lambda_config {
    pre_token_generation_config {
      lambda_arn     = aws_lambda_function.user_token_ms.arn
      lambda_version = "V2_0"
    }
  }
}

resource "aws_cognito_user_pool_domain" "hosted_ui" {
  domain                = "dsy1107-talleres360-${var.estudiante}"
  user_pool_id          = aws_cognito_user_pool.pool.id
  managed_login_version = 1
}

# --- La aplicación (cliente público, SPA React) ---
resource "aws_cognito_user_pool_client" "spa" {
  name         = "spa-react-talleres360"
  user_pool_id = aws_cognito_user_pool.pool.id

  generate_secret                      = false
  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_flows                  = ["code"]
  supported_identity_providers         = ["COGNITO"]

  # openid/email/profile son los scopes estándar de OIDC. Los scopes propios
  # (talleres/*, solicitudes/*) NO se agregan aquí a propósito: si estuvieran,
  # cualquier usuario podría pedirlos en /authorize sin importar su grupo.
  # Los concede el Lambda user-token-ms según el grupo del usuario.
  allowed_oauth_scopes = [
    "openid", "email", "profile", "aws.cognito.signin.user.admin",
  ]

  callback_urls = [var.frontend_local_url, local.url_amplify]
  logout_urls   = [var.frontend_local_url, local.url_amplify]

  explicit_auth_flows = ["ALLOW_USER_PASSWORD_AUTH", "ALLOW_REFRESH_TOKEN_AUTH"]

  access_token_validity = 60
  id_token_validity     = 60
  token_validity_units {
    access_token = "minutes"
    id_token     = "minutes"
  }
}

# --- Resource servers: declaran que los scopes EXISTEN, sin concedérselos a nadie ---
# El "name" y las "scope_description" de un resource server los valida Cognito
# contra el patron [\w\s+=,.@-]+ (solo ASCII): sin tildes ni enies.
resource "aws_cognito_resource_server" "talleres" {
  identifier   = "talleres"
  name         = "API de talleres"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "read"
    scope_description = "Consultar el catalogo de talleres"
  }
  scope {
    scope_name        = "write"
    scope_description = "Crear y editar talleres"
  }
}

resource "aws_cognito_resource_server" "solicitudes" {
  identifier   = "solicitudes"
  name         = "API de solicitudes de participacion"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "create"
    scope_description = "Solicitar participacion en un taller"
  }
  scope {
    scope_name        = "read"
    scope_description = "Listar todas las solicitudes"
  }
  scope {
    scope_name        = "approve"
    scope_description = "Aprobar o rechazar solicitudes"
  }
}

# --- EP3: scopes de los microservicios nuevos ---
resource "aws_cognito_resource_server" "notificaciones" {
  identifier   = "notificaciones"
  name         = "API de notificaciones y comprobantes"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "read"
    scope_description = "Leer mis notificaciones y comprobantes"
  }
}

resource "aws_cognito_resource_server" "mensajeria" {
  identifier   = "mensajeria"
  name         = "API administradora de RabbitMQ"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "admin"
    scope_description = "Crear y eliminar colas exchanges y bindings"
  }
}

# --- EP5: scopes de la analítica en tiempo real y de la administración de Kafka ---
resource "aws_cognito_resource_server" "analitica" {
  identifier   = "analitica"
  name         = "API de analitica en tiempo real"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "read"
    scope_description = "Ver metricas de demanda y alertas de ocupacion"
  }
}

resource "aws_cognito_resource_server" "streaming" {
  identifier   = "streaming"
  name         = "API administradora de Kafka"
  user_pool_id = aws_cognito_user_pool.pool.id

  scope {
    scope_name        = "admin"
    scope_description = "Administrar topicos configuraciones y consumer groups"
  }
}

# --- Grupos: aquí vive el permiso de cada persona (guía 1.3.11) ---
resource "aws_cognito_user_group" "solicitantes" {
  name         = "solicitantes"
  user_pool_id = aws_cognito_user_pool.pool.id
  description  = "Puede ver talleres y solicitar participacion"
}

resource "aws_cognito_user_group" "aprobadores" {
  name         = "aprobadores"
  user_pool_id = aws_cognito_user_pool.pool.id
  description  = "Puede ver talleres, publicarlos y aprobar/rechazar solicitudes"
}

resource "aws_cognito_user_group" "administradores" {
  name         = "administradores"
  user_pool_id = aws_cognito_user_pool.pool.id
  description  = "Administra RabbitMQ y Kafka y revisa la auditoria y la analitica"
}

# --- Usuarios de prueba ---
resource "aws_cognito_user" "solicitante_demo" {
  user_pool_id   = aws_cognito_user_pool.pool.id
  username       = var.usuario_demo_email
  password       = var.usuario_demo_password
  message_action = "SUPPRESS"

  attributes = {
    email          = var.usuario_demo_email
    email_verified = true
    name           = "Estudiante Solicitante"
  }
}

resource "aws_cognito_user_in_group" "demo_solicitante" {
  user_pool_id = aws_cognito_user_pool.pool.id
  group_name   = aws_cognito_user_group.solicitantes.name
  username     = aws_cognito_user.solicitante_demo.username
}

resource "aws_cognito_user" "aprobador_demo" {
  user_pool_id   = aws_cognito_user_pool.pool.id
  username       = var.aprobador_demo_email
  password       = var.aprobador_demo_password
  message_action = "SUPPRESS"

  attributes = {
    email          = var.aprobador_demo_email
    email_verified = true
    name           = "Estudiante Aprobador"
  }
}

resource "aws_cognito_user_in_group" "demo_aprobador" {
  user_pool_id = aws_cognito_user_pool.pool.id
  group_name   = aws_cognito_user_group.aprobadores.name
  username     = aws_cognito_user.aprobador_demo.username
}

resource "aws_cognito_user" "administrador_demo" {
  user_pool_id   = aws_cognito_user_pool.pool.id
  username       = var.administrador_demo_email
  password       = var.administrador_demo_password
  message_action = "SUPPRESS"

  attributes = {
    email          = var.administrador_demo_email
    email_verified = true
    name           = "Administrador Mensajeria"
  }
}

resource "aws_cognito_user_in_group" "demo_administrador" {
  user_pool_id = aws_cognito_user_pool.pool.id
  group_name   = aws_cognito_user_group.administradores.name
  username     = aws_cognito_user.administrador_demo.username
}
