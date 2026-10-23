locals {
  # Se completa una vez que Amplify existe (ver amplify.tf) y se usa en
  # Cognito (callback/logout): la barra final es a propósito, debe coincidir
  # carácter a carácter con callback_urls/logout_urls (guía 1.2.3b).
  url_amplify = "https://${aws_amplify_branch.main.branch_name}.${aws_amplify_app.front.default_domain}/"

  # El header Origin del navegador NUNCA lleva barra final: esta variante
  # sin ella es la que va en cors_configuration y en CORS_ALLOWED_ORIGINS.
  origen_amplify = "https://${aws_amplify_branch.main.branch_name}.${aws_amplify_app.front.default_domain}"
  origen_local   = trimsuffix(var.frontend_local_url, "/")

  # Los 3 microservicios Spring Boot (EP3). "con_bd": recibe las variables
  # de conexión a RDS (rabbit-admin-ms solo habla con RabbitMQ).
  microservicios = {
    talleres = {
      carpeta = "talleres-ms"
      puerto  = 8080
      con_bd  = true
    }
    notificaciones = {
      carpeta = "notificaciones-ms"
      puerto  = 8081
      con_bd  = true
    }
    rabbit-admin = {
      carpeta = "rabbit-admin-ms"
      puerto  = 8082
      con_bd  = false
    }
  }

  # Los 2 nodos del clúster (mismo host, puertos 5672 y 5673): el cliente
  # Spring AMQP se reconecta al otro nodo si uno cae.
  rabbitmq_addresses = "${aws_instance.rabbitmq.private_ip}:5672,${aws_instance.rabbitmq.private_ip}:5673"

  # Solo se usa en el primer apply, antes de que exista ninguna task de ECS.
  # scripts/publicar-ecs.sh actualiza el integration_uri real con la IP
  # pública de la task recién desplegada (guía 1.3.9).
  backend_ip_inicial = var.backend_ip_inicial

  # Método + ruta -> microservicio, scope exigido y path que se reenvía.
  # Esta tabla ES la política de autorización del sistema (guía 1.3.11):
  # no hay ningún otro "if" de permisos en ninguna otra parte del código.
  rutas_api = {
    "GET /api/talleres" = {
      servicio = "talleres"
      scope    = "talleres/read"
      path     = "/api/talleres"
    }
    "GET /api/talleres/{proxy+}" = {
      servicio = "talleres"
      scope    = "talleres/read"
      path     = "/api/talleres/{proxy}"
    }
    "POST /api/talleres" = {
      servicio = "talleres"
      scope    = "talleres/write"
      path     = "/api/talleres"
    }
    "PUT /api/talleres/{proxy+}" = {
      servicio = "talleres"
      scope    = "talleres/write"
      path     = "/api/talleres/{proxy}"
    }
    "DELETE /api/talleres/{proxy+}" = {
      servicio = "talleres"
      scope    = "talleres/write"
      path     = "/api/talleres/{proxy}"
    }
    "POST /api/solicitudes" = {
      servicio = "talleres"
      scope    = "solicitudes/create"
      path     = "/api/solicitudes"
    }
    "GET /api/solicitudes/mias" = {
      servicio = "talleres"
      scope    = "solicitudes/create"
      path     = "/api/solicitudes/mias"
    }
    "GET /api/solicitudes" = {
      servicio = "talleres"
      scope    = "solicitudes/read"
      path     = "/api/solicitudes"
    }
    "PATCH /api/solicitudes/{proxy+}" = {
      servicio = "talleres"
      scope    = "solicitudes/approve"
      path     = "/api/solicitudes/{proxy}"
    }
    # --- EP3: auditoría (talleres-ms), notificaciones-ms y rabbit-admin-ms ---
    "GET /api/auditoria" = {
      servicio = "talleres"
      scope    = "solicitudes/read"
      path     = "/api/auditoria"
    }
    "GET /api/notificaciones/mias" = {
      servicio = "notificaciones"
      scope    = "notificaciones/read"
      path     = "/api/notificaciones/mias"
    }
    "GET /api/comprobantes/mios" = {
      servicio = "notificaciones"
      scope    = "notificaciones/read"
      path     = "/api/comprobantes/mios"
    }
    "GET /api/admin/{proxy+}" = {
      servicio = "rabbit-admin"
      scope    = "mensajeria/admin"
      path     = "/api/admin/{proxy}"
    }
    "POST /api/admin/{proxy+}" = {
      servicio = "rabbit-admin"
      scope    = "mensajeria/admin"
      path     = "/api/admin/{proxy}"
    }
    "DELETE /api/admin/{proxy+}" = {
      servicio = "rabbit-admin"
      scope    = "mensajeria/admin"
      path     = "/api/admin/{proxy}"
    }
  }
}
