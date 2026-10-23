# Talleres360 · Frontend

SPA en React + Vite que consume la API de Talleres360 a través del API
Gateway, autenticándose contra Amazon Cognito con **Authorization Code +
PKCE** (cliente público, sin secreto).

## Vistas según el grupo Cognito del usuario

El front no decide roles: cada pestaña declara el scope que la habilita y se
lee del claim `scope` del access token (concedido por el Lambda
`user-token-ms` según el grupo).

| Pestaña | Scope | Microservicio | Contenido |
|---|---|---|---|
| Talleres | `talleres/read` | talleres-ms | Catálogo, solicitar (`solicitudes/create`), mis solicitudes, publicar taller (`talleres/write`) |
| Notificaciones | `notificaciones/read` | notificaciones-ms | Avisos y comprobantes generados **de forma asíncrona** desde RabbitMQ |
| Aprobaciones | `solicitudes/approve` | talleres-ms | Aprobar / rechazar (dispara los eventos) |
| Auditoría | `solicitudes/read` | talleres-ms | Eventos recibidos por la cola `talleres360.auditoria` |
| RabbitMQ | `mensajeria/admin` | rabbit-admin-ms | Nodos del clúster, colas/DLQ, exchanges, bindings; crear, eliminar, purgar, reprocesar DLQ y publicar mensajes de prueba |

| Usuario demo | Grupo |
|---|---|
| `solicitante@duoc.cl` | solicitantes |
| `aprobador@duoc.cl` | aprobadores |
| `admin@duoc.cl` | administradores |

## Configuración

```bash
cp .env.local.example .env.local
# reemplaza los 5 valores con:
terraform -chdir=../terraform output -raw env_frontend
```

## Desarrollo

```bash
npm install
npm run dev   # http://localhost:5173 (puerto fijo, strictPort)
```

## Build de producción (lo usa scripts/deploy-frontend.sh de Terraform)

```bash
npm run build   # genera dist/, listo para subir a Amplify
```

## Estructura

```
src/
├── auth.js        PKCE, /authorize, /token, /logout, decodificar JWT, scopes
├── api.js         llamadas REST con el access token (los 3 microservicios vía API Gateway)
├── formato.js     formato de fechas
├── App.jsx        barra, login/logout y pestañas condicionadas por scope
├── components/    Talleres · Solicitudes · Notificaciones · Auditoria · PanelMensajeria · comunes
└── index.css      estilos (claro/oscuro)
```
