# EP5 · Plataforma de streaming: 3 Zookeeper + 3 brokers Kafka + Kafka UI en
# una EC2, levantados con docker compose (carpeta kafka/ del repositorio).
# Los microservicios en ECS se conectan por la IP privada (puertos 9092-9094).

resource "aws_security_group" "kafka" {
  name        = "talleres360-kafka-${var.estudiante}"
  description = "Cluster Kafka (3 brokers + 3 Zookeeper) para Talleres360"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "Listener EXTERNAL de los 3 brokers desde las tasks de ECS"
    from_port       = 9092
    to_port         = 9094
    protocol        = "tcp"
    security_groups = [aws_security_group.tarea.id]
  }

  ingress {
    description = "Kafka UI (con usuario y clave)"
    from_port   = 8090
    to_port     = 8090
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

resource "aws_instance" "kafka" {
  ami                         = data.aws_ssm_parameter.al2023.value
  instance_type               = var.kafka_instance_type
  subnet_id                   = data.aws_subnets.publicas.ids[0]
  vpc_security_group_ids      = [aws_security_group.kafka.id]
  associate_public_ip_address = true
  key_name                    = var.ec2_key_name
  iam_instance_profile        = "LabInstanceProfile"

  root_block_device {
    volume_size = 30
    volume_type = "gp3"
  }

  # Los archivos van comprimidos (gzip + base64): user_data admite 16 KB.
  user_data = templatefile("${path.module}/kafka/user-data.sh.tftpl", {
    compose_b64 = base64gzip(file("${path.module}/../kafka/docker-compose.yml"))
    ui_b64      = base64gzip(file("${path.module}/../kafka/docker-compose.kafka-ui.yml"))
    topicos_b64 = base64gzip(file("${path.module}/../kafka/scripts/topicos.conf"))
    crear_b64   = base64gzip(file("${path.module}/../kafka/scripts/crear-topicos.sh"))
    estado_b64  = base64gzip(file("${path.module}/../kafka/scripts/estado.sh"))
    ui_usuario  = var.kafka_ui_user
    ui_clave    = var.kafka_ui_password
  })
  user_data_replace_on_change = true

  tags = {
    Name = "talleres360-kafka-${var.estudiante}"
  }
}
