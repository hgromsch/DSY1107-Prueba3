# Talleres360 + RabbitMQ — DSY1107 Desarrollo Cloud Native I · Evaluación Parcial 3 y 4

**Autor:** Heinrich Werner Gromsch Sanz (trabajo individual)

Sistema de **solicitud y aprobación de participación en talleres** (base de la
Prueba 1) al que se le incorpora **mensajería asíncrona con RabbitMQ**: un
clúster de 2 nodos levantado con docker-compose en AWS, 3 colas de trabajo
con sus DLQ, exchanges `direct` y `topic`, y un microservicio administrador.

> El frontend es **React** (no Angular) por indicación del docente.

## Estructura del repositorio

```
backend/
  talleres-ms/        Talleres y solicitudes (Prueba 1) + PRODUCTOR de eventos + consumidor de auditoría
  notificaciones-ms/  NUEVO · consume notificaciones y comprobantes, produce comprobante.emitido
  rabbit-admin-ms/    NUEVO · API REST para crear/eliminar colas, exchanges y bindings (RabbitAdminService)
frontend/             SPA React + Vite (login PKCE con Cognito, vistas por scope)
rabbitmq/             docker-compose.yml + rabbitmq.conf del clúster de 2 nodos
terraform/            Toda la infraestructura AWS (Cognito, API Gateway, ECS, RDS, Amplify, EC2 RabbitMQ)
.github/workflows/    build (matriz de 3 microservicios) y deploy
informe/              Informe técnico EP3 (INFORME.md / INFORME.docx) con evidencias
presentacion/         Presentación EP4 (PRESENTACION.pptx, con notas del orador)
```

## Arquitectura

```mermaid
flowchart LR
    U[Usuario] -->|PKCE| C[Cognito]
    F[React · Amplify] -->|Bearer JWT| G[API Gateway<br/>JWT authorizer + scopes]
    G --> T[talleres-ms]
    G --> N[notificaciones-ms]
    G --> A[rabbit-admin-ms]
    T & N --> D[(RDS PostgreSQL)]
    subgraph EC2 [EC2 · docker compose]
      R1[rabbitmq-1] <--> R2[rabbitmq-2]
    end
    T -- produce --> EC2
    N -- consume/produce --> EC2
    A -- RabbitAdmin + Management API --> EC2
```

### Rutas de mensajería

| Exchange (tipo) | Routing / binding key | Cola | Consumidor | DLQ |
|---|---|---|---|---|
| `talleres360.eventos` (**topic**) | `solicitud.*` | `talleres360.notificaciones` | notificaciones-ms · `NotificacionListener` | `talleres360.notificaciones.dlq` |
| `talleres360.documentos` (**direct**) | `comprobante.inscripcion` | `talleres360.comprobantes` | notificaciones-ms · `ComprobanteListener` | `talleres360.comprobantes.dlq` |
| `talleres360.eventos` (**topic**) | `#` | `talleres360.auditoria` | talleres-ms · `AuditoriaListener` | `talleres360.auditoria.dlq` |
| `talleres360.dlx` (**direct**) | `notificaciones` / `comprobantes` / `auditoria` / `no-enrutable` | las 4 DLQ | — (se inspeccionan / reprocesan) | — |

Productores: `talleres-ms` publica `solicitud.creada|aprobada|rechazada`,
`taller.publicado` y `comprobante.inscripcion`; `notificaciones-ms` publica
`comprobante.emitido`; `rabbit-admin-ms` publica mensajes de prueba.

### Manejo de errores en los consumidores (ACK manual)

| Resultado | Acción | Destino |
|---|---|---|
| Procesado | `basicAck` | se elimina |
| Mensaje inválido (no recuperable) | `basicNack(requeue=false)` | DLQ inmediata + log `ERROR` |
| BD caída / error transitorio (recuperable) | `basicNack(requeue=true)` | reintento; al superar `x-delivery-limit=3` el broker lo manda a la DLQ |
| Error inesperado | `basicNack(requeue=false)` | DLQ (evita bucles) |
| Mensaje sin cola destino (productor) | `ReturnsCallback` | `talleres360.no-enrutables.dlq` + log `ERROR` |

Las colas son **quorum** (replicadas en los 2 nodos) y los consumidores son
**idempotentes** (`eventoId` / `solicitudId` únicos), porque un mensaje puede
reentregarse.

## Puesta en marcha

```bash
# Local: clúster RabbitMQ + microservicios con H2
cd rabbitmq && docker compose up -d          # UI: http://localhost:15672 y :15673 (admin/admin123)
mvn -f backend/talleres-ms spring-boot:run   # 8080 (y 8081, 8082 para los otros dos)

# AWS (Learner Lab con credenciales vigentes)
cd terraform && terraform init && terraform apply
terraform/scripts/publicar-ecs.sh            # build + push + redeploy de los 3 microservicios
terraform/scripts/deploy-frontend.sh         # build + deploy del front en Amplify
```

Detalle en el README de cada carpeta.
