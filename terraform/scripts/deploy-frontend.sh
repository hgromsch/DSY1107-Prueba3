#!/usr/bin/env bash
# Compila el front con los valores REALES del despliegue (Amplify + API
# Gateway) y lo publica en Amplify Hosting con un despliegue manual
# (zip -> create-deployment -> PUT -> start-deployment), guía 1.2.9e.
#
# Uso:
#   scripts/deploy-frontend.sh              # publica en Amplify
#   scripts/deploy-frontend.sh --config-local   # solo regenera .env.local para desarrollar
set -euo pipefail

# El script vive en terraform/scripts/: la raíz del repo está dos niveles arriba.
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$RAIZ"

REGION=$(terraform -chdir=terraform output -raw aws_region)
AMPLIFY_APP_ID=$(terraform -chdir=terraform output -raw amplify_app_id)
AMPLIFY_URL=$(terraform -chdir=terraform output -raw amplify_url)
API_URL=$(terraform -chdir=terraform output -raw api_url)
COGNITO_DOMAIN=$(terraform -chdir=terraform output -raw cognito_domain)
COGNITO_CLIENT_ID=$(terraform -chdir=terraform output -raw cognito_client_id)

if [ "${1:-}" = "--config-local" ]; then
  cat > frontend/.env.local <<EOF
VITE_AWS_REGION=$REGION
VITE_COGNITO_DOMAIN=$COGNITO_DOMAIN
VITE_COGNITO_CLIENT_ID=$COGNITO_CLIENT_ID
VITE_REDIRECT_URI=http://localhost:5173/
VITE_API_URL=$API_URL
EOF
  echo "frontend/.env.local regenerado para desarrollo local."
  exit 0
fi

echo "==> Compilando el front apuntando a Amplify ($AMPLIFY_URL)"
cat > frontend/.env.production.local <<EOF
VITE_AWS_REGION=$REGION
VITE_COGNITO_DOMAIN=$COGNITO_DOMAIN
VITE_COGNITO_CLIENT_ID=$COGNITO_CLIENT_ID
VITE_REDIRECT_URI=$AMPLIFY_URL
VITE_API_URL=$API_URL
EOF

(cd frontend && npm install --silent && npm run build)

echo "==> Empaquetando dist/ (el contenido, no la carpeta)"
rm -f frontend/build.zip
(cd frontend/dist && zip -qr ../build.zip .)

echo "==> Creando el deployment en Amplify"
DEPLOY_JSON=$(aws amplify create-deployment --region "$REGION" --app-id "$AMPLIFY_APP_ID" --branch-name main)
JOB_ID=$(echo "$DEPLOY_JSON" | jq -r '.jobId')
UPLOAD_URL=$(echo "$DEPLOY_JSON" | jq -r '.zipUploadUrl')

echo "==> Subiendo el zip"
curl -s -X PUT -H "Content-Type: application/zip" --data-binary @frontend/build.zip "$UPLOAD_URL" >/dev/null

echo "==> Iniciando el despliegue (job $JOB_ID)"
aws amplify start-deployment --region "$REGION" --app-id "$AMPLIFY_APP_ID" --branch-name main --job-id "$JOB_ID" >/dev/null

echo "Publicado en $AMPLIFY_URL"
