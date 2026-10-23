# Talleres360 · Terraform

Infraestructura como código para todo el laboratorio: Cognito (tenant +
scopes por grupo), API Gateway (JWT authorizer + rutas por operación), ECS
Fargate (3 microservicios Spring Boot) + RDS Postgres, Amplify Hosting
(frontend React) y, desde la EP3, una EC2 que levanta el clúster RabbitMQ
de 2 nodos con docker compose.

## Recursos, por archivo

| Archivo         | Qué declara                                                        |
|------------------|---------------------------------------------------------------------|
| `versions.tf`    | Proveedor AWS + Archive, región, tags por defecto                   |
| `variables.tf`   | `estudiante`, credenciales de los usuarios demo, contraseña de la BD |
| `cognito.tf`     | User pool, dominio, app cliente SPA (PKCE), resource servers (talleres, solicitudes, notificaciones, mensajeria), grupos (solicitantes, aprobadores, administradores), usuarios demo |
| `lambda.tf`      | Lambda `user-token-ms` (Pre Token Generation V2) + permiso de invocación |
| `user-token-ms/` | Código del Lambda: mapea grupo Cognito → scopes                     |
| `locals.tf`      | `microservicios` (carpeta, puerto, BD), URLs y la tabla `rutas_api` (ruta → microservicio → scope → path) |
| `apigateway.tf`  | HTTP API, authorizer JWT, CORS, una integración+ruta por operación   |
| `rds.tf`         | VPC/subredes por defecto, Postgres, security group                  |
| `ecs.tf`         | Ruta a internet, y con `for_each` por microservicio: ECR, log group, task definition y servicio Fargate |
| `rabbitmq.tf`    | EC2 (Amazon Linux 2023) + security group; `user_data` instala Docker y ejecuta `docker compose up -d` con `../rabbitmq/` |
| `rabbitmq/`      | Plantilla del `user_data`                                            |
| `amplify.tf`     | App + rama de Amplify Hosting para el front                         |
| `outputs.tf`     | IDs, URLs y los bloques `env_frontend` / `env_backend`               |
| `scripts/`       | `publicar-ecs.sh [ms...]` (build+push+redeploy de los microservicios y reapunte del API Gateway) y `deploy-frontend.sh` |

## Orden de uso

```bash
# 0. Pulsa "Start Lab" en AWS Academy y copia las credenciales a ~/.aws/credentials
cd terraform
cp terraform.tfvars.example terraform.tfvars   # y edita "estudiante"

terraform init
terraform plan
terraform apply

# 1. Publicar los 3 microservicios (compila, construye cada imagen, la sube y
#    reapunta las integraciones del API Gateway a la IP de cada task nueva)
../terraform/scripts/publicar-ecs.sh   # o: cd .. && terraform/scripts/publicar-ecs.sh

# 2. Configurar y arrancar el front en local
cd ../frontend
cp .env.local.example .env.local
# pega el resultado de:
terraform -chdir=../terraform output -raw env_frontend
npm install && npm run dev

# 3. Publicar el front en Amplify (usa la URL real de Amplify, no localhost)
cd ..
terraform/scripts/deploy-frontend.sh
```

## Por qué estas decisiones (para la presentación EP2)

- **Doble validación de JWT**: el API Gateway (authorizer JWT) y el backend
  (Spring Security Resource Server) validan el token de forma independiente.
  Ninguno de los dos confía en el otro.
- **Autorización por scope, no por rol embebido en el front**: el Lambda
  `user-token-ms` concede `talleres/*` y `solicitudes/*` según el grupo
  Cognito del usuario. Ni el front ni el backend tienen un `if` de roles.
- **Una tabla, una sola vez** (`locals.rutas_api`): agregar una operación es
  agregar una fila; no hay lógica de autorización repartida en otro lugar.
- **`ignore_changes = [integration_uri]` / `[task_definition]`**: Terraform
  declara la infraestructura que cambia poco; el script de publicación
  cambia lo que cambia en cada commit (la imagen y la IP de la task). Sin
  esto, cada `terraform apply` revertiría el último despliegue.
- **VPC por defecto + `aws_route` explícita**: el Learner Lab no incluye la
  ruta 0.0.0.0/0 en la tabla principal; sin ella, ECS no puede bajar la
  imagen desde ECR (`ResourceInitializationError`).

## RabbitMQ en la nube (EP3)

```bash
terraform output rabbitmq_management_urls      # UI de los 2 nodos (admin / var.rabbitmq_password)
# Ver docker compose corriendo en la EC2 (Session Manager, sin SSH):
aws ssm start-session --target $(terraform output -raw rabbitmq_ec2_id)
#   cd /opt/talleres360-rabbitmq && docker compose ps
#   docker exec rabbitmq-1 rabbitmqctl cluster_status
```

Los microservicios reciben `RABBITMQ_ADDRESSES=<ip-privada>:5672,<ip-privada>:5673`:
el security group solo abre AMQP a las tasks de ECS.

## Al terminar

```bash
terraform destroy
```

## Solución a errores comunes

| Error de `terraform apply` | Causa | Solución |
|---|---|---|
| `InvalidParameterException ... at 'name' failed to satisfy constraint: ... [\w\s+=,.@-]+` en un `aws_cognito_resource_server` | Cognito valida `name`/`scope_description` contra un patrón solo ASCII: no acepta tildes ni eñes | Ya corregido en `cognito.tf` (sin acentos); si agregas nuevos scopes, no uses tildes en `name` ni en `scope_description` |
| `AccountIDs mismatch` al hacer plan | El `terraform.tfstate` es de otra cuenta de AWS Academy (se reinició el lab o cambió la cuenta) | Renombra/borra `terraform.tfstate*` y vuelve a aplicar desde cero |
| `RouteAlreadyExists` en `aws_route.salida_a_internet` | Algunas cuentas de AWS Academy ya traen la ruta 0.0.0.0/0 en la VPC por defecto (la guía 1.3.9 asume que no) | Pon `crear_ruta_internet = false` en `terraform.tfvars` y vuelve a aplicar |
