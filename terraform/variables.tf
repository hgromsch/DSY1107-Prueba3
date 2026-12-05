variable "aws_region" {
  description = "Región donde se despliega todo el laboratorio (AWS Academy solo habilita us-east-1)"
  type        = string
  default     = "us-east-1"
}

variable "estudiante" {
  description = "Identificador único (nombre/apellido/grupo) para no chocar con otras secciones en la misma cuenta de Academy"
  type        = string
}

# --- Cognito ---
variable "usuario_demo_email" {
  description = "Correo del usuario de prueba que crea Terraform"
  type        = string
  default     = "solicitante@duoc.cl"
}

variable "usuario_demo_password" {
  description = "Contraseña del usuario de prueba. Es un laboratorio de una clase: no usar en un entorno real."
  type        = string
  default     = "Duoc2026!"
  sensitive   = true
}

variable "aprobador_demo_email" {
  description = "Correo del usuario aprobador de prueba"
  type        = string
  default     = "aprobador@duoc.cl"
}

variable "aprobador_demo_password" {
  type      = string
  default   = "Duoc2026!"
  sensitive = true
}

variable "frontend_local_url" {
  description = "Origen del front en desarrollo local (Vite, puerto fijo 5173)"
  type        = string
  default     = "http://localhost:5173/"
}

# --- Base de datos ---
variable "db_username" {
  type    = string
  default = "talleres360"
}

variable "db_password" {
  type      = string
  sensitive = true
  default   = "Talleres360Lab!"
}

variable "db_name" {
  type    = string
  default = "talleres360"
}

# --- ECS ---
variable "backend_ip_inicial" {
  description = "IP de arranque para las integraciones del API Gateway antes de publicar la primera imagen. La reemplaza scripts/publicar-ecs.sh."
  type        = string
  default     = "127.0.0.1"
}

variable "crear_ruta_internet" {
  description = "Crea la ruta 0.0.0.0/0 en la tabla principal de la VPC por defecto. Ponlo en false si tu cuenta de AWS Academy ya la trae (error RouteAlreadyExists)."
  type        = bool
  default     = true
}

variable "administrador_demo_email" {
  description = "Usuario del grupo administradores (administra RabbitMQ desde el front)"
  type        = string
  default     = "admin@duoc.cl"
}

variable "administrador_demo_password" {
  type      = string
  default   = "Duoc2026!"
  sensitive = true
}

# --- RabbitMQ (EP3) ---
variable "rabbitmq_instance_type" {
  description = "EC2 que corre los 2 nodos del clúster con docker compose (t3.medium = 4 GB)"
  type        = string
  default     = "t3.medium"
}

variable "rabbitmq_user" {
  type    = string
  default = "admin"
}

variable "rabbitmq_password" {
  description = "Clave del usuario admin de RabbitMQ (AMQP y Management UI)"
  type        = string
  sensitive   = true
  default     = "Talleres360Rabbit!"
}

variable "rabbitmq_erlang_cookie" {
  description = "Secreto compartido con el que los 2 nodos se reconocen como clúster"
  type        = string
  sensitive   = true
  default     = "talleres360-erlang-cookie-dsy1107-2026"
}

variable "cidr_admin" {
  description = "Desde dónde se permite abrir la Management UI (15672/15673) y SSH. Idealmente tu IP pública /32."
  type        = string
  default     = "0.0.0.0/0"
}

variable "ec2_key_name" {
  description = "Key pair para SSH a la EC2 de RabbitMQ (en AWS Academy existe 'vockey'). null = sin key (usar Session Manager)."
  type        = string
  default     = "vockey"
}

# --- EP5: Kafka ---
variable "kafka_instance_type" {
  description = "EC2 para 3 Zookeeper + 3 brokers + Kafka UI (6 JVM: mínimo 8 GB de RAM)"
  type        = string
  default     = "t3.large"
}

variable "kafka_ui_user" {
  type    = string
  default = "admin"
}

variable "kafka_ui_password" {
  description = "Clave del login de Kafka UI (queda expuesta en el puerto 8090)"
  type        = string
  sensitive   = true
  default     = "Talleres360Kafka!"
}
