#!/usr/bin/env bash
# Crea los tópicos de scripts/topicos.conf y les aplica su configuración.
# Idempotente: si el tópico existe, solo corrige configuración y particiones.
#
#   Dentro de un contenedor con el CLI de Kafka (lo usa el servicio kafka-init):
#       BOOTSTRAP=kafka-1:29092 bash crear-topicos.sh
#   Desde el host (Mac / EC2), con el clúster arriba:
#       kafka/scripts/crear-topicos.sh
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Sin CLI de Kafka en este equipo: se copia y se ejecuta dentro de kafka-1.
if ! command -v kafka-topics >/dev/null 2>&1; then
  docker cp "$DIR/topicos.conf" kafka-1:/tmp/topicos.conf >/dev/null
  docker cp "$DIR/crear-topicos.sh" kafka-1:/tmp/crear-topicos.sh >/dev/null
  exec docker exec -e BOOTSTRAP="kafka-1:29092,kafka-2:29092,kafka-3:29092" -e CONF=/tmp/topicos.conf \
    kafka-1 bash /tmp/crear-topicos.sh
fi

BOOTSTRAP="${BOOTSTRAP:-localhost:29092}"
CONF="${CONF:-$DIR/topicos.conf}"
[ -f "$CONF" ] || { echo "No existe $CONF"; exit 1; }

echo "==> Esperando a que los 3 brokers estén registrados…"
for i in $(seq 1 30); do
  N=$(kafka-broker-api-versions --bootstrap-server "$BOOTSTRAP" 2>/dev/null | grep -c '(id:' || true)
  [ "$N" -ge 3 ] && break
  sleep 2
done
echo "    brokers disponibles: $N"

grep -v '^\s*#' "$CONF" | grep -v '^\s*$' | while IFS='|' read -r TOPICO PARTICIONES REPLICAS CONFIGS; do
  if kafka-topics --bootstrap-server "$BOOTSTRAP" --list | grep -qx "$TOPICO"; then
    echo "==> $TOPICO ya existe: se aplica su configuración"
    ACTUALES=$(kafka-topics --bootstrap-server "$BOOTSTRAP" --describe --topic "$TOPICO" | head -1 | sed -E 's/.*PartitionCount: ([0-9]+).*/\1/')
    if [ "$ACTUALES" -lt "$PARTICIONES" ]; then
      kafka-topics --bootstrap-server "$BOOTSTRAP" --alter --topic "$TOPICO" --partitions "$PARTICIONES"
    fi
  else
    echo "==> Creando $TOPICO ($PARTICIONES particiones x $REPLICAS réplicas)"
    kafka-topics --bootstrap-server "$BOOTSTRAP" --create --if-not-exists --topic "$TOPICO" \
      --partitions "$PARTICIONES" --replication-factor "$REPLICAS"
  fi
  kafka-configs --bootstrap-server "$BOOTSTRAP" --alter --entity-type topics --entity-name "$TOPICO" \
    --add-config "$CONFIGS" >/dev/null
done

echo "==> Tópicos del sistema:"
kafka-topics --bootstrap-server "$BOOTSTRAP" --describe --topic 'talleres360\..*' | grep -E '^Topic:' || true
