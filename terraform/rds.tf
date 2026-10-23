# Se reutiliza la VPC por defecto (igual que ecs.tf): esta EA trata de API
# Manager e identidad, no de diseño de redes.
data "aws_vpc" "default" {
  default = true
}

data "aws_subnets" "publicas" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.default.id]
  }
  filter {
    name   = "map-public-ip-on-launch"
    values = ["true"]
  }
}

resource "aws_security_group" "db" {
  name        = "talleres360-db-${var.estudiante}"
  description = "Permite Postgres solo desde la task de ECS"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "Postgres desde la task del backend"
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [aws_security_group.tarea.id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_db_subnet_group" "publicas" {
  name       = "talleres360-db-subnets-${var.estudiante}"
  subnet_ids = data.aws_subnets.publicas.ids
}

resource "aws_db_instance" "postgres" {
  identifier     = "talleres360-${var.estudiante}"
  engine         = "postgres"
  engine_version = "16"
  instance_class = "db.t3.micro"

  allocated_storage = 20
  storage_type      = "gp2"
  db_name           = var.db_name
  username          = var.db_username
  password          = var.db_password

  db_subnet_group_name   = aws_db_subnet_group.publicas.name
  vpc_security_group_ids = [aws_security_group.db.id]

  # Sin NAT Gateway en el Learner Lab, la task de ECS vive en una subred
  # pública; la base necesita ser alcanzable desde ahí sin un balanceador.
  publicly_accessible = true

  skip_final_snapshot = true
  apply_immediately   = true
}
