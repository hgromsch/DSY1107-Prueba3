# Kafka · 3 Zookeeper + 3 brokers + Kafka UI

| Archivo | Qué hace |
|---|---|
| `docker-compose.yml` | Ensemble de 3 Zookeeper, 3 brokers Confluent 7.7.1 y el servicio `kafka-init` que crea los tópicos |
| `docker-compose.kafka-ui.yml` | Kafka UI (provectuslabs 0.7.2) con login, en el puerto 8090 |
| `scripts/topicos.conf` | Política de tópicos: particiones, réplicas y configuración |
| `scripts/crear-topicos.sh` | Crea o corrige los tópicos de `topicos.conf` (idempotente) |
| `scripts/estado.sh` | Brokers, tópicos, particiones sub-replicadas y consumer groups con lag |
| `.env.example` | `KAFKA_HOST` (dirección que anuncian los brokers), credenciales de la UI, heap |

## Por qué 3 Zookeeper y 3 brokers

- **Zookeeper** decide por **mayoría (quórum)**: con 3 nodos basta que respondan 2.
  Sigue funcionando si cae uno; con 2 nodos, la caída de cualquiera lo detiene.
- **Brokers:** con 3, cada partición tiene **3 réplicas** en brokers distintos
  (1 líder + 2 seguidores). Con `acks=all` y `min.insync.replicas=2`:
  - cae 1 broker → se elige nuevo líder entre las réplicas al día (ISR) y se
    sigue leyendo **y escribiendo** sin perder mensajes;
  - caen 2 → se puede leer, pero el productor recibe `NotEnoughReplicas`
    (preferimos no escribir antes que arriesgar perder datos).
- `unclean.leader.election.enable=false`: nunca se elige de líder a una réplica atrasada.
- `auto.create.topics.enable=false`: los tópicos se crean a propósito, con su política.

## Listeners

| Listener | Dirección | Quién lo usa |
|---|---|---|
| `INTERNAL` | `kafka-N:29092` | Replicación entre brokers, Kafka UI, `kafka-init` |
| `EXTERNAL` | `${KAFKA_HOST}:9092 / 9093 / 9094` | Microservicios (en AWS, la IP privada de la EC2) |

## Uso

```bash
cp .env.example .env                                   # en local KAFKA_HOST=localhost
docker compose up -d                                   # ~1 min: ZK sanos → brokers sanos → kafka-init crea tópicos
docker compose -f docker-compose.kafka-ui.yml up -d    # http://localhost:8090
scripts/estado.sh

# Demostración de tolerancia a fallos
docker stop kafka-2 && scripts/estado.sh               # ISR baja a 2, los líderes se mueven; todo sigue funcionando
docker start kafka-2                                   # la réplica se pone al día y vuelve al ISR
```

En AWS lo levanta el `user_data` de la EC2 (`terraform/kafka.tf`) en
`/opt/talleres360-kafka`, con los mismos archivos.
