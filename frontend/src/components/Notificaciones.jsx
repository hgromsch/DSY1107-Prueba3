import { useCallback, useEffect, useState } from 'react'
import { listarMisComprobantes, listarMisNotificaciones } from '../api.js'
import { Mensaje, Seccion, Vacio } from './comunes.jsx'
import { fechaCorta } from '../formato.js'

const ICONO = {
    SOLICITUD_CREADA: '📨',
    SOLICITUD_APROBADA: '✅',
    SOLICITUD_RECHAZADA: '❌',
    COMPROBANTE_EMITIDO: '🎟️',
}

/**
 * Bandeja alimentada de forma ASÍNCRONA: notificaciones-ms consume las colas
 * talleres360.notificaciones y talleres360.comprobantes. Por eso, justo
 * después de solicitar o aprobar, el aviso puede tardar unos instantes.
 */
export function MisNotificaciones({ recargarTick }) {
    const [notificaciones, setNotificaciones] = useState([])
    const [comprobantes, setComprobantes] = useState([])
    const [error, setError] = useState(null)

    const cargar = useCallback(() => {
        Promise.all([listarMisNotificaciones(), listarMisComprobantes()])
            .then(([n, c]) => { setNotificaciones(n); setComprobantes(c); setError(null) })
            .catch((e) => setError(e.message))
    }, [])

    useEffect(() => {
        cargar()
        // Los mensajes se procesan en segundo plano: se refresca un par de veces.
        const t1 = setTimeout(cargar, 2000)
        const t2 = setTimeout(cargar, 5000)
        return () => { clearTimeout(t1); clearTimeout(t2) }
    }, [cargar, recargarTick])

    return (
        <div className="dos-columnas">
            <Seccion titulo="Notificaciones" descripcion="Generadas por notificaciones-ms desde la cola talleres360.notificaciones."
                     acciones={<button className="secundario" onClick={cargar}>Actualizar</button>}>
                <Mensaje texto={error} tipo="falla" />
                <ul className="lista">
                    {notificaciones.map((n) => (
                        <li key={n.id} className="notificacion">
                            <span className="icono">{ICONO[n.tipo] ?? '🔔'}</span>
                            <div>
                                <strong>{n.titulo}</strong>
                                <p>{n.mensaje}</p>
                                <span className="detalle">{fechaCorta(n.creadaEn)}</span>
                            </div>
                        </li>
                    ))}
                </ul>
                {notificaciones.length === 0 && <Vacio>Sin notificaciones todavía.</Vacio>}
            </Seccion>
            <Seccion titulo="Mis comprobantes" descripcion="Emitidos desde la cola talleres360.comprobantes (exchange direct).">
                <div className="comprobantes">
                    {comprobantes.map((c) => (
                        <article key={c.id} className="ticket">
                            <span className="ticket-codigo">{c.codigo}</span>
                            <strong>{c.tallerNombre}</strong>
                            <span className="detalle">Emitido {fechaCorta(c.emitidoEn)}</span>
                        </article>
                    ))}
                </div>
                {comprobantes.length === 0 && <Vacio>Cuando aprueben una solicitud, tu comprobante aparecerá aquí.</Vacio>}
            </Seccion>
        </div>
    )
}
