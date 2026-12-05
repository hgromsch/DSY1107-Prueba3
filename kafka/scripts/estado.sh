#!/usr/bin/env bash
# Inspección rápida del clúster por CLI (lo mismo que muestra Kafka UI):
# brokers, tópicos con líder/réplicas/ISR, particiones sub-replicadas,
# consumer groups con offsets y LAG por partición.
#
#   kafka/scripts/estado.sh            # todo
#   kafka/scripts/estado.sh grupos     # solo consumer groups
set -euo pipefail
B="kafka-1:29092,kafka-2:29092,kafka-3:29092"
k() { docker exec kafka-1 "$@"; }

if [ "${1:-todo}" != "grupos" ]; then
  echo "=============== Brokers ==============="
  k kafka-broker-api-versions --bootstrap-server "$B" | grep '(id:' | sed -E 's/ \(id: ([0-9]+) rack: ([^)]*)\).*/  broker \1/'
  echo
  echo "=============== Tópicos (líder, réplicas, ISR) ==============="
  k kafka-topics --bootstrap-server "$B" --describe --topic 'talleres360\..*'
  echo
  echo "=============== Particiones sub-replicadas (vacío = sano) ==============="
  k kafka-topics --bootstrap-server "$B" --describe --under-replicated-partitions
  echo
fi
echo "=============== Consumer groups: offsets y lag ==============="
for G in $(k kafka-consumer-groups --bootstrap-server "$B" --list | grep '^talleres360'); do
  k kafka-consumer-groups --bootstrap-server "$B" --describe --group "$G" 2>/dev/null
  echo
done
