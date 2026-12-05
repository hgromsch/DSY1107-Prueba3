// Todas las llamadas pasan por el API Gateway (VITE_API_URL) con el mismo
// access token: el permiso viaja en el token (claim "scope"). El Gateway
// enruta cada prefijo a su microservicio:
//   /api/talleres, /api/solicitudes, /api/auditoria  -> talleres-ms
//   /api/notificaciones, /api/comprobantes            -> notificaciones-ms
//   /api/admin/**                                     -> rabbit-admin-ms
//   /api/analitica/**                                 -> analitica-ms   (EP5, alimentado por Kafka)
//   /api/kafka/**                                     -> kafka-admin-ms (EP5, AdminClient de Kafka)
import { getAccessToken } from './auth.js'

const API_URL = import.meta.env.VITE_API_URL

async function solicitud(metodo, ruta, cuerpo) {
    const respuesta = await fetch(`${API_URL}${ruta}`, {
        method: metodo,
        headers: {
            Authorization: `Bearer ${getAccessToken()}`,
            ...(cuerpo ? { 'Content-Type': 'application/json' } : {}),
        },
        body: cuerpo ? JSON.stringify(cuerpo) : undefined,
    })
    const texto = await respuesta.text()
    let cuerpoRespuesta
    try {
        cuerpoRespuesta = texto ? JSON.parse(texto) : null
    } catch {
        cuerpoRespuesta = texto
    }
    if (!respuesta.ok) {
        const detalles = cuerpoRespuesta?.detalles?.length ? ` — ${cuerpoRespuesta.detalles.join('; ')}` : ''
        const mensaje = (cuerpoRespuesta?.message ?? `HTTP ${respuesta.status}`) + detalles
        const error = new Error(mensaje)
        error.status = respuesta.status
        error.cuerpo = cuerpoRespuesta
        throw error
    }
    return cuerpoRespuesta
}

// --- Talleres (talleres-ms) ---
export const listarTalleres = () => solicitud('GET', '/api/talleres')
export const crearTaller = (taller) => solicitud('POST', '/api/talleres', taller)

// --- Solicitudes (talleres-ms) ---
export const solicitarParticipacion = (tallerId) => solicitud('POST', '/api/solicitudes', { tallerId })
export const listarMisSolicitudes = () => solicitud('GET', '/api/solicitudes/mias')
export const listarSolicitudesPendientes = () => solicitud('GET', '/api/solicitudes?soloPendientes=true')
export const aprobarSolicitud = (id, comentario) => solicitud('PATCH', `/api/solicitudes/${id}/aprobar`, { comentario })
export const rechazarSolicitud = (id, comentario) => solicitud('PATCH', `/api/solicitudes/${id}/rechazar`, { comentario })

// --- Auditoría: eventos que llegaron por la cola talleres360.auditoria (talleres-ms) ---
export const listarAuditoria = () => solicitud('GET', '/api/auditoria')

// --- Notificaciones y comprobantes (notificaciones-ms, alimentado por RabbitMQ) ---
export const listarMisNotificaciones = () => solicitud('GET', '/api/notificaciones/mias')
export const listarMisComprobantes = () => solicitud('GET', '/api/comprobantes/mios')

// --- Administración de RabbitMQ (rabbit-admin-ms) ---
const nombre = (n) => encodeURIComponent(n)
export const admin = {
    cluster: () => solicitud('GET', '/api/admin/cluster'),
    colas: () => solicitud('GET', '/api/admin/queues'),
    crearCola: (cola) => solicitud('POST', '/api/admin/queues', cola),
    eliminarCola: (n) => solicitud('DELETE', `/api/admin/queues/${nombre(n)}`),
    purgarCola: (n) => solicitud('POST', `/api/admin/queues/${nombre(n)}/purge`),
    reprocesarDlq: (n) => solicitud('POST', `/api/admin/queues/${nombre(n)}/reprocess`),
    exchanges: () => solicitud('GET', '/api/admin/exchanges'),
    crearExchange: (ex) => solicitud('POST', '/api/admin/exchanges', ex),
    eliminarExchange: (n) => solicitud('DELETE', `/api/admin/exchanges/${nombre(n)}`),
    bindings: () => solicitud('GET', '/api/admin/bindings'),
    crearBinding: (b) => solicitud('POST', '/api/admin/bindings', b),
    eliminarBinding: ({ exchange, cola, routingKey }) => solicitud('DELETE',
        `/api/admin/bindings?${new URLSearchParams({ exchange, cola, routingKey })}`),
    publicar: (m) => solicitud('POST', '/api/admin/messages', m),
}

// --- Analítica en tiempo real (analitica-ms, consumidor del tópico talleres360.solicitudes.eventos) ---
export const analitica = {
    resumen: () => solicitud('GET', '/api/analitica/resumen'),
    talleres: () => solicitud('GET', '/api/analitica/talleres'),
    actividad: (minutos = 30) => solicitud('GET', `/api/analitica/actividad?minutos=${minutos}`),
    eventos: (limite = 15) => solicitud('GET', `/api/analitica/eventos?limite=${limite}`),
    fallidos: (limite = 10) => solicitud('GET', `/api/analitica/fallidos?limite=${limite}`),
    // notificaciones-ms: alertas creadas por el consumidor del tópico talleres360.ocupacion.talleres
    alertas: () => solicitud('GET', '/api/notificaciones/alertas'),
}

// --- Administración de Kafka (kafka-admin-ms) ---
export const kafka = {
    cluster: () => solicitud('GET', '/api/kafka/cluster'),
    topicos: () => solicitud('GET', '/api/kafka/topicos'),
    topico: (n) => solicitud('GET', `/api/kafka/topicos/${nombre(n)}`),
    crearTopico: (t) => solicitud('POST', '/api/kafka/topicos', t),
    configurar: (n, cambios) => solicitud('PUT', `/api/kafka/topicos/${nombre(n)}/configuracion`, cambios),
    particiones: (n, total) => solicitud('POST', `/api/kafka/topicos/${nombre(n)}/particiones`, { total }),
    eliminarTopico: (n) => solicitud('DELETE', `/api/kafka/topicos/${nombre(n)}`),
    sincronizar: () => solicitud('POST', '/api/kafka/topicos/sincronizar'),
    mensajes: (n, limite = 10) => solicitud('GET', `/api/kafka/topicos/${nombre(n)}/mensajes?limite=${limite}`),
    grupos: () => solicitud('GET', '/api/kafka/grupos'),
    grupo: (g) => solicitud('GET', `/api/kafka/grupos/${nombre(g)}`),
    resetear: (g, r) => solicitud('POST', `/api/kafka/grupos/${nombre(g)}/offsets`, r),
    eliminarGrupo: (g) => solicitud('DELETE', `/api/kafka/grupos/${nombre(g)}`),
    publicar: (m) => solicitud('POST', '/api/kafka/mensajes', m),
}
