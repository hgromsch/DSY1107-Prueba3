output "cognito_user_pool_id" {
  value = aws_cognito_user_pool.pool.id
}

output "aws_region" {
  value = var.aws_region
}

output "cognito_client_id" {
  value = aws_cognito_user_pool_client.spa.id
}

output "cognito_domain" {
  value = "https://${aws_cognito_user_pool_domain.hosted_ui.domain}.auth.${var.aws_region}.amazoncognito.com"
}

output "api_url" {
  description = "Base del API Manager que consume el front"
  value       = aws_apigatewayv2_api.api.api_endpoint
}

output "amplify_app_id" {
  description = "Lo necesita aws amplify create-deployment (scripts/deploy-frontend.sh)"
  value       = aws_amplify_app.front.id
}

output "amplify_url" {
  value = local.url_amplify
}

output "ecs_cluster" {
  value = aws_ecs_cluster.backend.name
}

# Lo que scripts/publicar-ecs.sh necesita de cada microservicio.
output "microservicios" {
  value = { for k, v in local.microservicios : k => {
    carpeta     = v.carpeta
    puerto      = v.puerto
    repositorio = aws_ecr_repository.ms[k].repository_url
    servicio    = aws_ecs_service.ms[k].name
    familia     = aws_ecs_task_definition.ms[k].family
  } }
}

output "api_id" {
  value = aws_apigatewayv2_api.api.id
}

# Id de cada integración + el path que le corresponde, para que
# scripts/publicar-ecs.sh pueda reapuntarlas a la IP de la task recién
# desplegada sin tener que repetir la tabla de rutas fuera de Terraform.
output "integraciones" {
  value = { for k, v in local.rutas_api : k => {
    id       = aws_apigatewayv2_integration.backend[k].id
    path     = v.path
    servicio = v.servicio
  } }
}

output "db_endpoint" {
  value = aws_db_instance.postgres.address
}

# Los 5 valores que necesita frontend/.env.local (guía 1.2.9b, adaptada).
output "env_frontend" {
  value = <<-EOT
    VITE_AWS_REGION=${var.aws_region}
    VITE_COGNITO_DOMAIN=https://${aws_cognito_user_pool_domain.hosted_ui.domain}.auth.${var.aws_region}.amazoncognito.com
    VITE_COGNITO_CLIENT_ID=${aws_cognito_user_pool_client.spa.id}
    VITE_REDIRECT_URI=${var.frontend_local_url}
    VITE_API_URL=${aws_apigatewayv2_api.api.api_endpoint}
  EOT
}

# Las variables que necesita backend/ (las mismas que inyecta ecs.tf).
output "env_backend" {
  value     = <<-EOT
    SPRING_DATASOURCE_URL=jdbc:postgresql://${aws_db_instance.postgres.address}:5432/${var.db_name}?sslmode=require
    SPRING_DATASOURCE_USERNAME=${var.db_username}
    COGNITO_ISSUER_URI=https://cognito-idp.${var.aws_region}.amazonaws.com/${aws_cognito_user_pool.pool.id}
    COGNITO_CLIENT_ID=${aws_cognito_user_pool_client.spa.id}
    CORS_ALLOWED_ORIGINS=${local.origen_local},${local.origen_amplify}
  EOT
  sensitive = false
}

# --- RabbitMQ (EP3) ---
output "rabbitmq_ec2_id" {
  value = aws_instance.rabbitmq.id
}

output "rabbitmq_ip_publica" {
  value = aws_instance.rabbitmq.public_ip
}

output "rabbitmq_management_urls" {
  description = "Management UI de cada nodo (usuario var.rabbitmq_user)"
  value = [
    "http://${aws_instance.rabbitmq.public_ip}:15672",
    "http://${aws_instance.rabbitmq.public_ip}:15673",
  ]
}

output "rabbitmq_addresses" {
  value = local.rabbitmq_addresses
}

# --- EP5: Kafka ---
output "kafka_ui_url" {
  description = "Kafka UI (usuario/clave: kafka_ui_user / kafka_ui_password)"
  value       = "http://${aws_instance.kafka.public_ip}:8090"
}

output "kafka_instance_id" {
  value = aws_instance.kafka.id
}

output "kafka_bootstrap_privado" {
  value = local.kafka_bootstrap
}
