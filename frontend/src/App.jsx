import { useEffect, useState } from 'react'
import {
    configuracionIncompleta, login, logout, procesarRetorno,
    getTokens, getAccessToken, getIdToken, decodificarJwt, estaExpirado, tieneScope,
} from './auth.js'
import { solicitarParticipacion } from './api.js'
import { Mensaje } from './components/comunes.jsx'
import { ListaTalleres, NuevoTaller } from './components/Talleres.jsx'
import { MisSolicitudes, SolicitudesPendientes } from './components/Solicitudes.jsx'
import { MisNotificaciones } from './components/Notificaciones.jsx'
import { Auditoria } from './components/Auditoria.jsx'
import { PanelMensajeria } from './components/PanelMensajeria.jsx'
import { AnaliticaEnVivo } from './components/AnaliticaEnVivo.jsx'
import { PanelKafka } from './components/PanelKafka.jsx'

/**
 * Cada pestaña declara el scope que la habilita: el front no conoce roles,
 * solo lee el claim "scope" del access token que emitió Cognito.
 */
const PESTANAS = [
    { id: 'talleres', etiqueta: 'Talleres', scope: 'talleres/read' },
    { id: 'notificaciones', etiqueta: 'Notificaciones', scope: 'notificaciones/read' },
    { id: 'aprobaciones', etiqueta: 'Aprobaciones', scope: 'solicitudes/approve' },
    { id: 'auditoria', etiqueta: 'Auditoría', scope: 'solicitudes/read' },
    { id: 'analitica', etiqueta: 'Analítica en vivo', scope: 'analitica/read' },
    { id: 'mensajeria', etiqueta: 'RabbitMQ', scope: 'mensajeria/admin' },
    { id: 'kafka', etiqueta: 'Kafka', scope: 'streaming/admin' },
]

function Bienvenida() {
    return (
        <div className="bienvenida">
            <h2>Solicita tu cupo en los talleres de la escuela</h2>
            <p>Inicia sesión con tu cuenta institucional para ver el catálogo, solicitar participación y
                recibir tu comprobante de inscripción.</p>
            <button onClick={login}>Iniciar sesión con Cognito</button>
        </div>
    )
}

export default function App() {
    const [tokens, setTokens] = useState(getTokens())
    const [error, setError] = useState(null)
    const [recargarTick, setRecargarTick] = useState(0)
    const [pestana, setPestana] = useState(null)
    const faltantes = configuracionIncompleta()

    useEffect(() => {
        procesarRetorno()
            .then((nuevos) => nuevos && setTokens(nuevos))
            .catch((e) => setError(e.message))
    }, [])

    if (faltantes.length > 0) {
        return (
            <main>
                <h1>Talleres360</h1>
                <p>Falta configurar: {faltantes.join(', ')} (ver .env.local)</p>
            </main>
        )
    }

    const sesionActiva = Boolean(tokens) && !estaExpirado(getAccessToken())
    const idClaims = decodificarJwt(getIdToken())
    const visibles = sesionActiva ? PESTANAS.filter((p) => tieneScope(p.scope)) : []
    const activa = visibles.find((p) => p.id === pestana) ?? visibles[0]
    const recargar = () => setRecargarTick((t) => t + 1)

    async function solicitar(tallerId, recargarTalleres) {
        try {
            await solicitarParticipacion(tallerId)
            recargarTalleres()
            recargar()
        } catch (e) {
            setError(e.message)
        }
    }

    return (
        <>
            <header className="barra">
                <div className="barra-contenido">
                    <div className="marca">
                        <span className="logo">T</span>
                        <div>
                            <strong>Talleres360</strong>
                            <span>Solicitud y aprobación de talleres</span>
                        </div>
                    </div>
                    {sesionActiva && (
                        <div className="sesion">
                            <span className="usuario">{idClaims?.email ?? idClaims?.['cognito:username']}</span>
                            <button className="secundario" onClick={logout}>Cerrar sesión</button>
                        </div>
                    )}
                </div>
                {visibles.length > 0 && (
                    <nav className="pestanas">
                        {visibles.map((p) => (
                            <button key={p.id} className={p.id === activa?.id ? 'activa' : ''} onClick={() => setPestana(p.id)}>
                                {p.etiqueta}
                            </button>
                        ))}
                    </nav>
                )}
            </header>

            <main>
                <Mensaje texto={error} tipo="falla" />
                {!sesionActiva && <Bienvenida />}
                {sesionActiva && visibles.length === 0 && (
                    <p>Tu usuario no pertenece a ningún grupo (solicitantes/aprobadores/administradores). Pide a un
                        administrador que te agregue a uno en Cognito.</p>
                )}
                {activa?.id === 'talleres' && (
                    <>
                        <ListaTalleres puedeSolicitar={tieneScope('solicitudes/create')} onSolicitar={solicitar} recargarTick={recargarTick} />
                        {tieneScope('solicitudes/create') && <MisSolicitudes recargarTick={recargarTick} />}
                        {tieneScope('talleres/write') && <NuevoTaller onCreado={recargar} />}
                    </>
                )}
                {activa?.id === 'notificaciones' && <MisNotificaciones recargarTick={recargarTick} />}
                {activa?.id === 'aprobaciones' && <SolicitudesPendientes onResuelta={recargar} />}
                {activa?.id === 'auditoria' && <Auditoria />}
                {activa?.id === 'analitica' && <AnaliticaEnVivo />}
                {activa?.id === 'mensajeria' && <PanelMensajeria />}
                {activa?.id === 'kafka' && <PanelKafka />}
            </main>
        </>
    )
}
