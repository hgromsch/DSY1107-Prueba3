# EP3 · Clúster RabbitMQ de 2 nodos en una EC2, levantado con docker compose
# (guía 2.3.1). Los microservicios en ECS se conectan por la IP privada.
data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

resource "aws_security_group" "rabbitmq" {
  name        = "talleres360-rabbitmq-${var.estudiante}"
  description = "Cluster RabbitMQ (2 nodos) para Talleres360"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "AMQP de ambos nodos desde las tasks de ECS"
    from_port       = 5672
    to_port         = 5673
    protocol        = "tcp"
    security_groups = [aws_security_group.tarea.id]
  }

  ingress {
    description     = "API de management para rabbit-admin-ms"
    from_port       = 15672
    to_port         = 15673
    protocol        = "tcp"
    security_groups = [aws_security_group.tarea.id]
  }

  ingress {
    description = "Management UI de ambos nodos (demo)"
    from_port   = 15672
    to_port     = 15673
    protocol    = "tcp"
    cidr_blocks = [var.cidr_admin]
  }

  ingress {
    description = "SSH / EC2 Instance Connect"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.cidr_admin]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_instance" "rabbitmq" {
  ami                         = data.aws_ssm_parameter.al2023.value
  instance_type               = var.rabbitmq_instance_type
  subnet_id                   = data.aws_subnets.publicas.ids[0]
  vpc_security_group_ids      = [aws_security_group.rabbitmq.id]
  associate_public_ip_address = true
  key_name                    = var.ec2_key_name
  # Perfil que AWS Academy ya trae: habilita Session Manager (aws ssm).
  iam_instance_profile = "LabInstanceProfile"

  root_block_device {
    volume_size = 20
    volume_type = "gp3"
  }

  user_data = templatefile("${path.module}/rabbitmq/user-data.sh.tftpl", {
    compose_b64 = filebase64("${path.module}/../rabbitmq/docker-compose.yml")
    conf_b64    = filebase64("${path.module}/../rabbitmq/rabbitmq.conf")
    usuario     = var.rabbitmq_user
    clave       = var.rabbitmq_password
    cookie      = var.rabbitmq_erlang_cookie
  })
  # Si cambia el compose o la configuración, se recrea la instancia.
  user_data_replace_on_change = true

  tags = {
    Name = "talleres360-rabbitmq-${var.estudiante}"
  }
}
