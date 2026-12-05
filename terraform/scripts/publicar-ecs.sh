#!/usr/bin/env bash
# Publica los microservicios en ECS Fargate y reapunta las integraciones del
# API Gateway a la IP pública de cada task recién desplegada (guía 1.3.9).
#
# Uso (desde cualquier directorio):
#   terraform/scripts/publicar-ecs.sh                    # los 5 microservicios
#   SALTAR_PRUEBAS=1 terraform/scripts/publicar-ecs.sh   # sin correr las pruebas (ya pasaron en el CI)
#   terraform/scripts/publicar-ecs.sh notificaciones     # solo uno (o varios)
# Nombres válidos: talleres, notificaciones, rabbit-admin, analitica, kafka-admin
set -euo pipefail

# El script vive en terraform/scripts/: la raíz del repo está dos niveles arriba.
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$RAIZ"

TF="terraform -chdir=terraform"
REGION=$($TF output -raw aws_region)
CLUSTER=$($TF output -raw ecs_cluster)
API_ID=$($TF output -raw api_id)
MS_JSON=$($TF output -json microservicios)
INTEGRACIONES=$($TF output -json integraciones)

if [ $# -gt 0 ]; then SERVICIOS=("$@"); else SERVICIOS=($(echo "$MS_JSON" | jq -r 'keys[]')); fi

REGISTRO=$(echo "$MS_JSON" | jq -r 'first(.[]).repositorio' | cut -d/ -f1)
echo "==> Autenticando contra ECR ($REGISTRO)"
aws ecr get-login-password --region "$REGION" | docker login --username AWS --password-stdin "$REGISTRO"

# ---- 1. Compilar, construir, subir y redesplegar cada microservicio ----
for MS in "${SERVICIOS[@]}"; do
  CARPETA=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].carpeta')
  REPO=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].repositorio')
  SERVICIO=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].servicio')
  FAMILIA=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].familia')
  [ "$CARPETA" = "null" ] && { echo "Microservicio desconocido: $MS"; exit 1; }

  if [ -z "${SALTAR_PRUEBAS:-}" ]; then
    echo "==> [$MS] mvn verify (corre las pruebas)"
    mvn -q -f "backend/$CARPETA" verify
  fi
  echo "==> [$MS] docker build linux/amd64 + push"
  docker build -q --platform linux/amd64 -t "$REPO:latest" "backend/$CARPETA" >/dev/null
  docker push -q "$REPO:latest" >/dev/null
  # --task-definition con solo la familia toma la última revisión ACTIVE: un
  # cambio en ecs.tf se aplica aquí pese al ignore_changes del servicio.
  aws ecs update-service --cluster "$CLUSTER" --service "$SERVICIO" \
    --task-definition "$FAMILIA" --force-new-deployment --region "$REGION" >/dev/null
  echo "==> [$MS] redespliegue solicitado"
done

# ---- 2. Esperar cada task nueva y reapuntar sus rutas del API Gateway ----
for MS in "${SERVICIOS[@]}"; do
  SERVICIO=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].servicio')
  PUERTO=$(echo "$MS_JSON" | jq -r --arg m "$MS" '.[$m].puerto')
  echo "==> [$MS] esperando a que el servicio se estabilice…"
  aws ecs wait services-stable --cluster "$CLUSTER" --services "$SERVICIO" --region "$REGION" || true

  TASK_ARN=$(aws ecs list-tasks --cluster "$CLUSTER" --service-name "$SERVICIO" --desired-status RUNNING \
    --region "$REGION" --query 'taskArns[0]' --output text)
  if [ -z "$TASK_ARN" ] || [ "$TASK_ARN" = "None" ]; then
    echo "[$MS] no hay task RUNNING. Revisa: aws ecs describe-services --cluster $CLUSTER --services $SERVICIO"
    exit 1
  fi
  ENI_ID=$(aws ecs describe-tasks --cluster "$CLUSTER" --tasks "$TASK_ARN" --region "$REGION" \
    --query 'tasks[0].attachments[0].details[?name==`networkInterfaceId`].value' --output text)
  IP=$(aws ec2 describe-network-interfaces --network-interface-ids "$ENI_ID" --region "$REGION" \
    --query 'NetworkInterfaces[0].Association.PublicIp' --output text)
  echo "    [$MS] task en $IP:$PUERTO"

  echo "$INTEGRACIONES" | jq -r --arg m "$MS" 'to_entries[] | select(.value.servicio == $m) | "\(.value.id) \(.value.path)"' |
    while read -r ID PATH_RUTA; do
      aws apigatewayv2 update-integration --region "$REGION" --api-id "$API_ID" \
        --integration-id "$ID" --integration-uri "http://$IP:$PUERTO$PATH_RUTA" >/dev/null
      echo "    integración $ID -> http://$IP:$PUERTO$PATH_RUTA"
    done
done

API_URL=$($TF output -raw api_url)
echo "Listo. Prueba sin token (debe dar 401):"
curl -s -o /dev/null -w "GET /api/talleres sin token -> %{http_code}\n" "$API_URL/api/talleres"
