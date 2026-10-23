---
title: "Informe Técnico — Talleres360 + RabbitMQ"
subtitle: "DSY1107 · Desarrollo Cloud Native I · Evaluación Parcial N°3 (Encargo)"
author: "Heinrich Werner Gromsch Sanz"
date: "Octubre 2026"
lang: es
---

# 1. Introducción

En la Evaluación Parcial N°1 y N°2 se construyó **Talleres360**, un sistema de
solicitud y aprobación de participación en talleres: un usuario del grupo
*solicitantes* pide un cupo y un usuario del grupo *aprobadores* lo aprueba o
rechaza. La solución corre en AWS con un frontend React (Amplify), Amazon
Cognito como IDaaS (OAuth 2.0 + PKCE), API Gateway como API Manager que valida
el JWT, un backend Spring Boot en ECS Fargate y una base PostgreSQL en RDS,
todo declarado con Terraform.

Esta entrega incorpora **mensajería asíncrona con RabbitMQ** sobre esa misma
infraestructura, para resolver tareas que no deben bloquear la respuesta al
usuario: **notificar** cada cambio de una solicitud, **generar el comprobante
(ticket) de inscripción** cuando se aprueba y **auditar** todos los eventos
del sistema. El desafío es hacerlo sin afectar la lógica existente: el flujo
REST de la Prueba 1 sigue funcionando igual aunque el broker no esté
disponible.

> **Nota sobre el frontend:** la pauta indica Angular, pero el docente pidió
> que el frontend fuera React; se mantiene React (Vite) igual que en la Prueba 1.
> El trabajo se realizó de forma individual.

# 2. Arquitectura

```
                         ┌──────────────── AWS (us-east-1) ─────────────────────────────┐
 Usuario ─PKCE─> Cognito │                                                              │
   │                     │   API Gateway (JWT authorizer + scope por ruta)               │
   └─ React (Amplify) ───┼──> /api/talleres, /api/solicitudes, /api/auditoria ─> talleres-ms ──┐
                         │──> /api/notificaciones, /api/comprobantes ───────> notificaciones-ms ┼─> RDS PostgreSQL
                         │──> /api/admin/** ─────────────────────────────────> rabbit-admin-ms  │
                         │                        ECS Fargate (3 tasks)            │            │
                         │                                                         ▼            │
                         │   EC2 · docker compose:  rabbitmq-1 ⇄ rabbitmq-2  (talleres360-cluster)
                         └──────────────────────────────────────────────────────────────┘
```

| Componente | Tecnología | Responsabilidad |
|---|---|---|
| Frontend | React 19 + Vite, Amplify Hosting | Login PKCE, vistas por scope, panel de administración de RabbitMQ |
| IDaaS | Amazon Cognito + Lambda Pre Token Generation | Usuarios, grupos y scopes del access token |
| API Manager | API Gateway HTTP API | Valida el JWT y el scope de cada ruta; enruta a cada microservicio |
| `talleres-ms` | Spring Boot 3 / Java 21, ECS | Talleres y solicitudes (Prueba 1) + **productor** de eventos + **consumidor** de auditoría |
| `notificaciones-ms` | Spring Boot 3 / Java 21, ECS | **Consumidor** de notificaciones y comprobantes, **productor** de `comprobante.emitido` |
| `rabbit-admin-ms` | Spring Boot 3 / Java 21, ECS | **Administrador**: crea y elimina colas, exchanges y bindings; publica mensajes de prueba |
| Broker | RabbitMQ 3.13, 2 nodos en clúster | Exchanges, colas quorum replicadas, DLX/DLQ |
| Datos | RDS PostgreSQL 16 | Tablas propias de cada microservicio |
| IaC | Terraform | Toda la infraestructura, incluida la EC2 del clúster |

# 3. Diseño de la mensajería

## 3.1 Casos de uso y rutas

| # | Caso de uso | Exchange (tipo) | Routing / binding key | Cola | Consumidor | DLQ |
|---|---|---|---|---|---|---|
| 1 | Notificar al solicitante | `talleres360.eventos` (**topic**) | `solicitud.*` | `talleres360.notificaciones` | `NotificacionListener` (notificaciones-ms) | `talleres360.notificaciones.dlq` |
| 2 | Emitir comprobante de inscripción | `talleres360.documentos` (**direct**) | `comprobante.inscripcion` | `talleres360.comprobantes` | `ComprobanteListener` (notificaciones-ms) | `talleres360.comprobantes.dlq` |
| 3 | Auditar todos los eventos | `talleres360.eventos` (**topic**) | `#` | `talleres360.auditoria` | `AuditoriaListener` (talleres-ms) | `talleres360.auditoria.dlq` |
| — | Mensajes sin cola destino | `talleres360.dlx` (**direct**) | `no-enrutable` | `talleres360.no-enrutables.dlq` | — | — |

Se usa **topic** para los eventos de dominio porque un mismo evento interesa a
varios consumidores según un patrón (la auditoría escucha `#`, las
notificaciones solo `solicitud.*`), y **direct** para la orden de generar un
documento, que tiene un único destinatario. El **DLX** es un exchange direct
compartido: cada cola declara `x-dead-letter-exchange = talleres360.dlx` y su
propia `x-dead-letter-routing-key`, de modo que cada DLQ recibe solo lo de su cola.

Flujo al aprobar una solicitud:

1. `SolicitudService.aprobar()` guarda en RDS y publica un evento de dominio en memoria.
2. Tras el *commit*, `PublicadorEventos` envía `solicitud.aprobada` al topic y
   `comprobante.inscripcion` al direct.
3. `notificaciones-ms` crea la notificación ("¡Solicitud aprobada!") y, en
   paralelo, emite el comprobante `T360-2026-000001`, notifica al usuario y
   publica `comprobante.emitido`.
4. `talleres-ms` registra en la auditoría los tres eventos (`#`).

## 3.2 Configuración centralizada (`application.yml` + `@ConfigurationProperties`)

Todos los nombres viven en el bloque `mensajeria:` del `application.yml` de
cada microservicio y se leen con un `record` tipado y validado
(`MensajeriaProperties`, `@Validated` + `@NotBlank`): si falta un nombre, la
aplicación no arranca. Ninguna clase de negocio contiene nombres de colas o
exchanges; los `@RabbitListener` usan placeholders
(`queues = "${mensajeria.colas.auditoria.nombre}"`).

```yaml
mensajeria:
  exchanges:
    eventos: talleres360.eventos           # topic
    documentos: talleres360.documentos     # direct
    dead-letter: talleres360.dlx           # direct
  routing-keys:
    solicitud-creada: solicitud.creada
    solicitud-aprobada: solicitud.aprobada
    comprobante-inscripcion: comprobante.inscripcion
  colas:
    auditoria:
      nombre: talleres360.auditoria
      patron: "#"
      dlq: talleres360.auditoria.dlq
      dlq-routing-key: auditoria
  politica:
    max-entregas: 3          # x-delivery-limit
    dlq-ttl-ms: 604800000    # 7 días en las DLQ
```

## 3.3 Beans de Queue, Exchange y Binding por caso de uso

Cada microservicio tiene una clase `RabbitMQConfig` (`@Configuration`) que
declara, por caso de uso, la cola de trabajo, su DLQ y ambos bindings, además
de los exchanges. Un diagrama en el Javadoc documenta cada ruta. Extracto
(`notificaciones-ms`):

```java
@Bean
public Queue colaComprobantes() { return colaDeTrabajo(props.colas().comprobantes()); }

@Bean
public Binding bindingComprobantes() {
    return BindingBuilder.bind(colaComprobantes()).to(documentosExchange())
            .with(props.colas().comprobantes().patron());
}

private Queue colaDeTrabajo(ColaConDlq cola) {
    return QueueBuilder.durable(cola.nombre())
            .quorum()                                       // replicada en los 2 nodos
            .deliveryLimit(props.politica().maxEntregas())  // reintentos acotados
            .deadLetterExchange(props.exchanges().deadLetter())
            .deadLetterRoutingKey(cola.dlqRoutingKey())
            .build();
}
```

Las colas son **quorum**: el clúster las replica en ambos nodos (Raft) y el
líder de cada una se reparte entre ellos (`queue_leader_locator = balanced`).

## 3.4 Separación entre negocio y mensajería

```
mensajeria/
  config/      MensajeriaProperties · RabbitMQConfig
  productor/   PublicadorEventos · ManejadorMensajesNoEntregados
  consumidor/  ConsumidorConAck · LectorEventos · excepciones
               auditoria/AuditoriaListener · notificacion/NotificacionListener · comprobante/ComprobanteListener
  mensaje/     EventoMensaje (contrato JSON)
```

- Los servicios de dominio (`SolicitudService`, `TallerService`,
  `ComprobanteService`) **no importan nada de RabbitMQ**: publican un evento
  de dominio con `ApplicationEventPublisher` (una línea).
- `PublicadorEventos` escucha esos eventos con
  `@TransactionalEventListener(phase = AFTER_COMMIT)`: nunca se anuncia algo
  que no quedó guardado, y si el broker está caído se registra el error en el
  log sin afectar la respuesta HTTP (la lógica de la Prueba 1 no cambia).
- Los listeners solo traducen el mensaje y llaman al servicio de negocio.

## 3.5 Consumidores con `@RabbitListener` agrupados por dominio

Cada consumidor es una clase anotada con `@RabbitListener(id = ...)` dentro
del subpaquete de su dominio funcional: `auditoria`, `notificacion` y
`comprobante`. Todos extienden `ConsumidorConAck`, que concentra la política
de confirmación (patrón *template method*).

## 3.6 Confirmación de mensajes (ACK manual) y manejo de errores

Con `acknowledge-mode: manual`, cada consumidor confirma explícitamente:

| Resultado de `procesar()` | Acción | Destino | Log |
|---|---|---|---|
| OK | `channel.basicAck(tag, false)` | se elimina de la cola | `INFO [ACK]` |
| `MensajeInvalidoException` (JSON inválido, faltan datos) — **no recuperable** | `basicNack(tag, false, false)` | DLQ inmediata | `ERROR [NACK -> DLQ]` |
| `ErrorRecuperableException`, `TransientDataAccessException`, `CannotCreateTransactionException` (BD caída) — **recuperable** | `basicNack(tag, false, true)` | se reencola; al superar `x-delivery-limit = 3` el broker lo envía a la DLQ | `WARN [NACK -> REINTENTO]` con número de entrega |
| Cualquier otra excepción | `basicNack(tag, false, false)` | DLQ (evita bucles infinitos) | `ERROR [NACK -> DLQ]` |

Decisiones complementarias:

- **Idempotencia:** como un mensaje puede reentregarse, los consumidores
  descartan duplicados (`eventoId` único en auditoría y notificaciones,
  `solicitudId` único en comprobantes).
- **Deserialización controlada:** el conversor JSON se asigna solo al
  `RabbitTemplate` (productor). Los listeners reciben el `Message` crudo y
  `LectorEventos` lo valida; así un JSON inválido es un error controlado que
  va a la DLQ y no una excepción del contenedor que deje el mensaje sin ACK
  (error detectado y corregido en las pruebas locales).
- **Mensajes no entregados en el productor:** `publisher-confirm-type:
  correlated`, `publisher-returns: true` y `mandatory: true`. Si el broker
  devuelve un mensaje porque ninguna cola coincide con la routing key,
  `ManejadorMensajesNoEntregados` lo registra en el log y lo reenvía a
  `talleres360.no-enrutables.dlq`; si el broker rechaza la publicación
  (`nack`), también se registra.
- **Retención en DLQ:** 7 días (`x-message-ttl`) y máximo 10.000 mensajes;
  el administrador puede **reprocesarlas** (devolver cada mensaje a su
  exchange y routing key de origen leyendo el header `x-death`).

# 4. Microservicio administrador (`rabbit-admin-ms`)

## 4.1 API REST

| Método | Ruta | Respuesta |
|---|---|---|
| GET | `/api/admin/cluster` | Clúster, versión y nodos |
| GET | `/api/admin/queues` · `/api/admin/queues/{nombre}` | 200 |
| POST | `/api/admin/queues` | 201 + `Location` |
| DELETE | `/api/admin/queues/{nombre}?soloSiVacia=true` | 200 / 404 / 409 |
| POST | `/api/admin/queues/{nombre}/purge` | 200 |
| POST | `/api/admin/queues/{dlq}/reprocess` | 200 |
| GET · POST | `/api/admin/exchanges` | 200 · 201 |
| DELETE | `/api/admin/exchanges/{nombre}` | 200 / 404 / 409 |
| GET · POST | `/api/admin/bindings` | 200 · 201 |
| DELETE | `/api/admin/bindings?exchange=&cola=&routingKey=` | 200 |
| POST | `/api/admin/messages` | 202 `{confirmado, enrutado}` |

Recursos en plural, verbos HTTP según la operación, códigos de estado
consistentes y documentación en el Javadoc de cada controlador. Todo exige el
scope `mensajeria/admin` (grupo Cognito `administradores`), validado tanto por
el API Gateway como por el propio microservicio.

## 4.2 `RabbitAdminService`

Toda la lógica de administración está encapsulada en `RabbitAdminService`
(equivalente al `RabbitResourceManager` de la guía 2.3.1). Los controladores
solo invocan métodos de alto nivel (`crearCola`, `eliminarExchange`,
`crearBinding`, `reprocesarDlq`, ...) y no conocen `RabbitAdmin`, canales
AMQP ni la API de management. Internamente usa:

- `RabbitAdmin` (AMQP) para **crear y eliminar** colas, exchanges y bindings.
- `RabbitManagementClient` (API HTTP del plugin de management) **solo para
  listar** y para leer el estado de los nodos del clúster.

Además protege la topología del sistema: los nombres listados en
`mensajeria.recursos-protegidos` no se pueden eliminar (409).

## 4.3 Validación de entrada

Los cuerpos son `record` con Bean Validation y anotaciones compuestas propias:

- `@NombreRecurso`: no vacío, ≤ 255 caracteres, solo `[A-Za-z0-9._:-]`, sin el
  prefijo reservado `amq.`.
- `@RoutingKey`: ≤ 255 caracteres, sin espacios, admite `*` y `#`.
- Reglas cruzadas con `@AssertTrue`: una cola QUORUM no puede ser no-durable;
  `maxEntregas` solo aplica a QUORUM; `conDlq` exige `deadLetterExchange`.
- Tipos como `enum` (`CLASSIC|QUORUM`, `DIRECT|TOPIC|FANOUT|HEADERS`).
- Variables de ruta validadas con `@NombreRecurso`.

Ejemplo de respuesta 400:

```json
{ "status": 400, "message": "Parámetros inválidos",
  "detalles": ["dlqConExchange: conDlq=true requiere deadLetterExchange",
               "nombre: debe tener 1-255 caracteres [A-Za-z0-9._:-], sin espacios ni el prefijo reservado 'amq.'"] }
```

# 5. Clúster RabbitMQ con docker-compose en AWS

`rabbitmq/docker-compose.yml` define dos servicios (`rabbitmq-1`,
`rabbitmq-2`, imagen `rabbitmq:3.13-management-alpine`) en una red bridge,
con la **misma cookie de Erlang**, volúmenes propios y `rabbitmq.conf` con
*peer discovery* `classic_config`. `rabbitmq-2` espera a que `rabbitmq-1`
esté *healthy* para unirse a su clúster.

En AWS, `terraform/rabbitmq.tf` crea una EC2 (Amazon Linux 2023, t3.medium)
cuyo `user_data` instala Docker y Compose, copia esos mismos archivos y
ejecuta `docker compose up -d`. El security group abre AMQP (5672-5673) y la
API de management solo a las tasks de ECS, y la UI de management a la IP de
administración. Los microservicios reciben ambos nodos en
`RABBITMQ_ADDRESSES`, por lo que el cliente se reconecta al otro nodo si uno
cae.

# 6. Seguridad e integración con la Prueba 1

- El frontend inicia sesión con **OAuth 2.0 Authorization Code + PKCE** contra
  Cognito y envía el access token (JWT) como `Bearer` en cada llamada.
- El **API Gateway** valida firma, issuer, `client_id` y el **scope** exigido
  por cada ruta (tabla `rutas_api` en `locals.tf`).
- Cada microservicio vuelve a validar el JWT (Spring Security Resource
  Server + `CognitoClientIdValidator`) y autoriza con `@PreAuthorize`.
- Nuevos scopes: `notificaciones/read` (solicitantes) y `mensajeria/admin`
  (nuevo grupo `administradores`), asignados por el Lambda `user-token-ms`.
- Cada repositorio/carpeta tiene su `.gitignore` (target/, node_modules/,
  dist/, `.env*`, `*.tfstate`, `*.tfvars`).

# 7. Pruebas

| Microservicio | Pruebas | Qué verifican |
|---|---|---|
| talleres-ms | 15 | Reglas de negocio + publicación del evento correcto; productor (exchange/routing key, broker caído no propaga error); consumidor: ACK, NACK→DLQ (JSON inválido, evento sin tipo), NACK→reintento (BD con timeout); seguridad 401/403/200 |
| notificaciones-ms | 9 | Consumidor de comprobantes (ACK, DLQ, reintento, error inesperado); idempotencia del comprobante; seguridad |
| rabbit-admin-ms | 14 | Validación de la API (400 nombre vacío/espacios/`amq.`, tipo inválido, combinaciones inválidas), 201 con `Location`, 409 protegido; servicio: argumentos de la cola quorum + DLQ + binding, duplicado, exchange inexistente |

Además se ejecutó una **prueba de extremo a extremo** en local (clúster real
de 2 nodos + los 3 microservicios) y luego en AWS: solicitar → aprobar →
notificaciones + comprobante + auditoría; mensajes inválidos terminan en la
DLQ de cada cola; mensajes no enrutables terminan en
`talleres360.no-enrutables.dlq`; el reproceso devuelve los mensajes a su cola.

# 8. Evidencias

Todas las capturas se tomaron sobre el despliegue real en AWS Academy (cuenta del laboratorio, región us-east-1).

![Figura 1. Los tres microservicios activos en ECS Fargate (1/1 task running cada uno).](img/ecs-servicios.png){ width=95% }

![Figura 2. Ruta del API Gateway con el authorizer JWT de Cognito adjunto.](img/apigw-ruta-auth.png){ width=95% }

![Figura 3. Validación del JWT en el API Gateway desplegado: 401 sin token o con token falso, 403 sin el scope, 200 con el token correcto.](img/term-jwt.png){ width=95% }

![Figura 4. Usuarios del tenant en Cognito, uno por grupo.](img/cognito-usuarios.png){ width=95% }

![Figura 5. Dentro de la EC2: docker-compose ps con los dos nodos healthy y cluster_status con ambos nodos corriendo.](img/term-ec2.png){ width=95% }

![Figura 6. Management UI: los dos nodos del clúster talleres360-cluster.](img/crop-rmq1-nodos.png){ width=95% }

![Figura 7. Las tres colas quorum con DLX y delivery limit, y sus DLQ (con un mensaje rechazado cada una).](img/crop-colas.png){ width=95% }

![Figura 8. Bindings del exchange topic talleres360.eventos.](img/crop-bind-eventos.png){ width=95% }

![Figura 9. Binding del exchange direct talleres360.documentos.](img/crop-bind-documentos.png){ width=95% }

![Figura 10. CloudWatch Logs: productor, ACK de los consumidores, NACK→DLQ de mensajes inválidos y mensaje no enrutable.](img/term-logs.png){ width=95% }

![Figura 11. Mensaje en la DLQ con el header x-death (exchange, cola y motivo de origen).](img/crop-dlq-mensaje.png){ width=95% }

![Figura 12. Panel de administración de RabbitMQ en el frontend (consume rabbit-admin-ms).](img/front-adm-panel.png){ width=95% }

![Figura 13. Notificaciones y comprobantes generados de forma asíncrona, vistos por el solicitante.](img/front-notif.png){ width=95% }

![Figura 14. Auditoría de eventos recibidos por la cola talleres360.auditoria.](img/front-apr-3.png){ width=95% }



# 9. Conclusiones

La incorporación de RabbitMQ desacopla las tareas secundarias (avisos,
documentos y auditoría) del flujo principal: aprobar una solicitud responde
de inmediato y el resto ocurre de forma asíncrona y tolerante a fallos. Las
decisiones clave fueron publicar después del commit, confirmar manualmente
cada mensaje distinguiendo errores recuperables de no recuperables, acotar
los reintentos con `x-delivery-limit`, conservar los fallidos en DLQ con
posibilidad de reproceso, y mantener toda la configuración centralizada y
separada del código de negocio. El clúster de dos nodos con colas quorum
replica los mensajes entre nodos, y el microservicio administrador permite
operar la topología de forma segura y validada desde el propio frontend.
