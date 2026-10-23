# Clúster RabbitMQ (2 nodos) con docker-compose

Basado en la guía 2.3.1. Ambos nodos comparten la cookie de Erlang y se
descubren con `classic_config` (`rabbitmq.conf`), formando el clúster
`talleres360-cluster`.

| Nodo | AMQP | Management UI |
|---|---|---|
| `rabbit@rabbitmq-1` | 5672 | http://&lt;host&gt;:15672 |
| `rabbit@rabbitmq-2` | 5673 | http://&lt;host&gt;:15673 |

```bash
cp .env.example .env            # opcional: credenciales propias
docker compose up -d
docker compose ps
docker exec rabbitmq-1 rabbitmqctl cluster_status
```

Diferencias respecto de la guía, y por qué:

- **Imagen `rabbitmq:3.13-management-alpine`** y el archivo montado en
  `conf.d/` (no reemplaza el `rabbitmq.conf` base de la imagen).
- **Sin `management.load_definitions`**: la topología (colas, exchanges,
  bindings) la declaran los microservicios como beans de Spring; un
  `definitions.json` duplicaría esos nombres en otro lugar.
- **`queue_leader_locator = balanced`** en vez de `queue_master_location = all`
  (valor que RabbitMQ no reconoce): reparte el líder de cada cola quorum entre
  los nodos.
- **`depends_on: service_healthy`**: el nodo 2 espera a que el 1 responda, así
  se une a su clúster en lugar de formar uno propio.

En AWS, Terraform (`terraform/rabbitmq.tf`) crea una EC2 cuyo `user_data`
instala Docker + Compose, copia estos mismos dos archivos a
`/opt/talleres360-rabbitmq` y ejecuta `docker compose up -d`.
