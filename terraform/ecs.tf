# --- La ruta a internet que la VPC por defecto del lab no trae ---
data "aws_internet_gateway" "default" {
  filter {
    name   = "attachment.vpc-id"
    values = [data.aws_vpc.default.id]
  }
}

data "aws_route_table" "principal" {
  vpc_id = data.aws_vpc.default.id
  filter {
    name   = "association.main"
    values = ["true"]
  }
}

resource "aws_route" "salida_a_internet" {
  # Algunas cuentas de AWS Academy ya traen la ruta 0.0.0.0/0 en la tabla
  # principal (a diferencia de lo que asume la guía 1.3.9); si el apply
  # falla con "RouteAlreadyExists", pon crear_ruta_internet=false y reaplica.
  count = var.crear_ruta_internet ? 1 : 0

  route_table_id         = data.aws_route_table.principal.id
  destination_cidr_block = "0.0.0.0/0"
  gateway_id             = data.aws_internet_gateway.default.id
}

# --- Un repositorio de imágenes y un log group por microservicio ---
resource "aws_ecr_repository" "ms" {
  for_each     = local.microservicios
  name         = "talleres360-${each.key}-${var.estudiante}"
  force_delete = true

  image_scanning_configuration {
    scan_on_push = false
  }
}

resource "aws_cloudwatch_log_group" "ms" {
  for_each          = local.microservicios
  name              = "/ecs/talleres360-${each.key}-${var.estudiante}"
  retention_in_days = 7
}

# --- La puerta: sin balanceador, el API Gateway llama directo por internet ---
resource "aws_security_group" "tarea" {
  name        = "talleres360-tarea-${var.estudiante}"
  description = "Microservicios Talleres360 en Fargate"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description = "El API Gateway llama directo (sin balanceador): 8080-8084"
    from_port   = 8080
    to_port     = 8084
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_ecs_cluster" "backend" {
  name = "talleres360-${var.estudiante}"
}

locals {
  # Variables comunes a los 5 microservicios: identidad (Cognito), CORS, RabbitMQ y Kafka.
  env_comun = [
    { name = "COGNITO_ISSUER_URI", value = "https://cognito-idp.${var.aws_region}.amazonaws.com/${aws_cognito_user_pool.pool.id}" },
    { name = "COGNITO_CLIENT_ID", value = aws_cognito_user_pool_client.spa.id },
    { name = "CORS_ALLOWED_ORIGINS", value = "${local.origen_local},${local.origen_amplify}" },
    { name = "RABBITMQ_ADDRESSES", value = local.rabbitmq_addresses },
    { name = "RABBITMQ_USERNAME", value = var.rabbitmq_user },
    { name = "RABBITMQ_PASSWORD", value = var.rabbitmq_password },
    { name = "RABBITMQ_MANAGEMENT_URL", value = "http://${aws_instance.rabbitmq.private_ip}:15672" },
    { name = "KAFKA_BOOTSTRAP_SERVERS", value = local.kafka_bootstrap },
  ]
  # tcpKeepAlive evita que un NAT/security group corte en silencio una
  # conexión inactiva: sin esto, Hikari reusa una conexión "zombie" y se
  # cuelga varios segundos, agotando el healthcheck de ECS.
  env_bd = [
    { name = "SPRING_DATASOURCE_URL", value = "jdbc:postgresql://${aws_db_instance.postgres.address}:5432/${var.db_name}?sslmode=require&tcpKeepAlive=true" },
    { name = "SPRING_DATASOURCE_USERNAME", value = var.db_username },
    { name = "SPRING_DATASOURCE_PASSWORD", value = var.db_password },
  ]
}

resource "aws_ecs_task_definition" "ms" {
  for_each                 = local.microservicios
  family                   = "talleres360-${each.key}-${var.estudiante}"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  # 512/1024 dejaba a Spring Boot arrancando en 45-55s, casi sin margen frente
  # al startPeriod del healthcheck: ECS mataba la task en bucle. Más CPU
  # acelera el arranque de la JVM.
  cpu                = 1024
  memory             = 2048
  execution_role_arn = "arn:aws:iam::${data.aws_caller_identity.actual.account_id}:role/LabRole"
  task_role_arn      = "arn:aws:iam::${data.aws_caller_identity.actual.account_id}:role/LabRole"

  # El build se hace con --platform linux/amd64 en publicar-ecs.sh: los dos
  # valores no pueden desincronizarse (guía 1.3.9).
  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name         = each.key
      image        = "${aws_ecr_repository.ms[each.key].repository_url}:latest"
      portMappings = [{ containerPort = each.value.puerto, protocol = "tcp" }]
      environment = concat(
        [{ name = "SERVER_PORT", value = tostring(each.value.puerto) }],
        local.env_comun,
        each.value.con_bd ? local.env_bd : [],
      )
      healthCheck = {
        command     = ["CMD-SHELL", "curl -f http://localhost:${each.value.puerto}/actuator/health || exit 1"]
        interval    = 15
        timeout     = 5
        retries     = 5
        startPeriod = 150
      }
      logConfiguration = {
        logDriver = "awslogs"
        options = {
          "awslogs-group"         = aws_cloudwatch_log_group.ms[each.key].name
          "awslogs-region"        = var.aws_region
          "awslogs-stream-prefix" = each.key
        }
      }
    }
  ])
}

resource "aws_ecs_service" "ms" {
  for_each        = local.microservicios
  name            = "talleres360-${each.key}-${var.estudiante}"
  cluster         = aws_ecs_cluster.backend.id
  task_definition = aws_ecs_task_definition.ms[each.key].arn
  desired_count   = 1
  launch_type     = "FARGATE"

  network_configuration {
    subnets          = data.aws_subnets.publicas.ids
    security_groups  = [aws_security_group.tarea.id]
    assign_public_ip = true
  }

  # El servicio no espera a que la imagen real esté publicada (eso lo hace
  # scripts/publicar-ecs.sh) ni vuelve a la revisión inicial en cada apply.
  wait_for_steady_state = false

  lifecycle {
    ignore_changes = [task_definition]
  }
}
