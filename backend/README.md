# Backend · 3 microservicios Spring Boot 3 (Java 21)

| Microservicio | Puerto | Responsabilidad | RabbitMQ |
|---|---|---|---|
| [`talleres-ms`](talleres-ms) | 8080 | Talleres, solicitudes, aprobación (Prueba 1) + auditoría | Productor de eventos; consumidor de `talleres360.auditoria` |
| [`notificaciones-ms`](notificaciones-ms) | 8081 | Notificaciones al solicitante y comprobantes de inscripción | Consumidor de `talleres360.notificaciones` y `talleres360.comprobantes`; productor de `comprobante.emitido` |
| [`rabbit-admin-ms`](rabbit-admin-ms) | 8082 | Administración de RabbitMQ por API REST | `RabbitAdmin` + API de management; productor de mensajes de prueba |

Los tres validan el JWT de Cognito (firma JWKS, issuer y `client_id`) y
autorizan por scope con `@PreAuthorize`.

## Organización del código de mensajería (igual en los tres)

```
mensajeria/
  config/      MensajeriaProperties (nombres desde application.yml) + RabbitMQConfig (beans Queue/Exchange/Binding)
  productor/   PublicadorEventos (AFTER_COMMIT) + ManejadorMensajesNoEntregados (returns/confirms)
  consumidor/  ConsumidorConAck (ACK/NACK/DLQ) + LectorEventos + un subpaquete por dominio:
               auditoria/ · notificacion/ · comprobante/
  mensaje/     EventoMensaje (contrato JSON compartido)
```

Los servicios de negocio no conocen RabbitMQ: publican un evento de dominio
con `ApplicationEventPublisher` y `PublicadorEventos` lo envía al broker
**después del commit**, así un broker caído no rompe la operación REST.

## API del administrador (`rabbit-admin-ms`, scope `mensajeria/admin`)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/admin/cluster` | Nombre del clúster, versión y nodos |
| GET | `/api/admin/queues` · `/{nombre}` | Lista / detalle de colas |
| POST | `/api/admin/queues` | Crea una cola (`CLASSIC`/`QUORUM`, TTL, max-length, delivery-limit, DLQ opcional) → 201 |
| DELETE | `/api/admin/queues/{nombre}?soloSiVacia=` | Elimina (409 si es protegida) |
| POST | `/api/admin/queues/{nombre}/purge` | Vacía la cola |
| POST | `/api/admin/queues/{dlq}/reprocess` | Devuelve los mensajes de una DLQ a su origen (`x-death`) |
| GET / POST | `/api/admin/exchanges` | Lista / crea (`DIRECT`, `TOPIC`, `FANOUT`, `HEADERS`) |
| DELETE | `/api/admin/exchanges/{nombre}` | Elimina |
| GET / POST | `/api/admin/bindings` | Lista / crea `{exchange, cola, routingKey}` |
| DELETE | `/api/admin/bindings?exchange=&cola=&routingKey=` | Elimina |
| POST | `/api/admin/messages` | Publica un mensaje de prueba (202, informa `confirmado` y `enrutado`) |

Validación: DTO con Bean Validation (`@NombreRecurso`, `@RoutingKey`,
`@AssertTrue` para combinaciones inválidas). Respuestas de error `ApiError`
con `detalles` por campo: 400 entrada inválida, 404 inexistente, 409
duplicado/protegido/`PRECONDITION_FAILED`, 502 broker no disponible.

## Pruebas

```bash
for m in talleres-ms notificaciones-ms rabbit-admin-ms; do mvn -q -f $m test; done
```

38 pruebas: rutas ACK / NACK→DLQ / NACK→reintento de los consumidores,
productor (exchanges y routing keys correctos, broker caído no propaga
error), idempotencia de comprobantes, validación de la API del
administrador (400/409/201) y seguridad (401/403/200).
