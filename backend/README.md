# Backend · 5 microservicios Spring Boot 3 (Java 21)

| Microservicio | Puerto | Responsabilidad | RabbitMQ |
|---|---|---|---|
| [`talleres-ms`](talleres-ms) | 8080 | Talleres, solicitudes, aprobación (Prueba 1) + auditoría | Productor de eventos; consumidor de `talleres360.auditoria` |
| [`notificaciones-ms`](notificaciones-ms) | 8081 | Notificaciones al solicitante y comprobantes de inscripción | Consumidor de `talleres360.notificaciones` y `talleres360.comprobantes`; productor de `comprobante.emitido` |
| [`rabbit-admin-ms`](rabbit-admin-ms) | 8082 | Administración de RabbitMQ por API REST | `RabbitAdmin` + API de management; productor de mensajes de prueba |
| [`analitica-ms`](analitica-ms) | 8083 | **EP5** · Métricas de demanda y ocupación en tiempo real | — |
| [`kafka-admin-ms`](kafka-admin-ms) | 8084 | **EP5** · Administración de Kafka por API REST | — |

### Kafka (EP5)

| Microservicio | Produce | Consume (consumer group) |
|---|---|---|
| talleres-ms | `talleres360.solicitudes.eventos` (`SolicitudEventoDTO`, clave `tallerId`, después del commit) | `talleres360.ocupacion.talleres` (`talleres360-catalogo`) → nivel de demanda en el catálogo |
| analitica-ms | `talleres360.ocupacion.talleres` (`OcupacionTallerDTO`, envío síncrono para reintentar si falla) | `talleres360.solicitudes.eventos` (`talleres360-analitica`, concurrencia 3 = 1 hilo por partición); ambos `.DLT` (`talleres360-monitor-dlt`) |
| notificaciones-ms | — | `talleres360.ocupacion.talleres` (`talleres360-alertas-ocupacion`) → alerta a aprobadores al pasar a ALTA o AGOTADO |
| kafka-admin-ms | mensajes de prueba (texto tal cual) | visor sin consumer group (`assign` manual, no confirma offsets) |

Paquete `streaming/` (igual en los tres que usan Kafka):

```
streaming/
  config/      StreamingProperties (tópicos, grupos, reintentos desde application.yml)
               KafkaErrorConfig (DefaultErrorHandler + backoff exponencial + DeadLetterPublishingRecoverer)
  evento/      DTO versionados (record + Bean Validation): SolicitudEventoDTO, OcupacionTallerDTO
  productor/   publicador con callback (partición/offset en el log)
  consumidor/  @KafkaListener por dominio + ValidadorEventos + ContextoLog (MDC: tópico, partición, offset, clave)
```

## API del administrador de Kafka (`kafka-admin-ms`, scope `streaming/admin`)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/kafka/cluster` | Id del clúster, controlador, brokers (líderes y réplicas por broker), particiones sub-replicadas |
| GET | `/api/kafka/topicos` | Tópicos con particiones, réplicas, `cleanup.policy`, retención, `min.insync.replicas`, mensajes retenidos |
| GET | `/api/kafka/topicos/{t}` | Particiones (líder, réplicas, ISR, offsets) y configuración |
| POST | `/api/kafka/topicos` | Crea (`nombre`, `particiones` 1–30, `replicas` 1–3, `configuracion`) → 201 |
| PUT | `/api/kafka/topicos/{t}/configuracion` | `establecer` / `restablecer` claves (solo las de `kafka-admin.claves-editables`) |
| POST | `/api/kafka/topicos/{t}/particiones` | Aumenta particiones (400 si se intenta reducir) |
| DELETE | `/api/kafka/topicos/{t}` | Elimina (409 si es un tópico del sistema) |
| POST | `/api/kafka/topicos/sincronizar` | Aplica la política declarada (crea / corrige; idempotente) |
| GET | `/api/kafka/topicos/{t}/mensajes?limite=` | Últimos mensajes con sus headers (incluye los del DLT) |
| GET | `/api/kafka/grupos` · `/{g}` | Consumer groups: estado, miembros, partición de cada consumidor, offsets y **lag** |
| POST | `/api/kafka/grupos/{g}/offsets` | Reset a `EARLIEST` / `LATEST` / `TIMESTAMP` (409 si el grupo tiene consumidores) |
| DELETE | `/api/kafka/grupos/{g}` | Elimina un grupo sin consumidores |
| POST | `/api/kafka/mensajes` | Publica mensajes de prueba (p. ej. JSON inválido para ver el DLT) |

Los cinco validan el JWT de Cognito (firma JWKS, issuer y `client_id`) y
autorizan por scope con `@PreAuthorize`.

## Organización del código de mensajería RabbitMQ (Prueba 2)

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
for m in talleres-ms notificaciones-ms rabbit-admin-ms analitica-ms kafka-admin-ms; do mvn -q -f $m test; done
```

EP5: **prueba de integración con Kafka embebido** en analitica-ms (evento
válido → métricas → tópico de ocupación; JSON ilegible y evento inválido →
DLT sin bloquear la partición) y en kafka-admin-ms (clúster embebido de **3
brokers**: crear 3×3 con ISR completo, modificar/restablecer configuración,
aumentar particiones, política protegida, sincronizar, consumer group con lag
y reset de offsets). Más pruebas unitarias de productores, consumidores,
cálculo de demanda y alertas.

Prueba 2: rutas ACK / NACK→DLQ / NACK→reintento de los consumidores,
productor (exchanges y routing keys correctos, broker caído no propaga
error), idempotencia de comprobantes, validación de la API del
administrador (400/409/201) y seguridad (401/403/200).
