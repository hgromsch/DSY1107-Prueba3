import { useCallback, useEffect, useState } from 'react'
import { aprobarSolicitud, listarMisSolicitudes, listarSolicitudesPendientes, rechazarSolicitud } from '../api.js'
import { Badge, Mensaje, Seccion, Vacio } from './comunes.jsx'
import { fechaCorta } from '../formato.js'

export function MisSolicitudes({ recargarTick }) {
    const [solicitudes, setSolicitudes] = useState([])
    const [error, setError] = useState(null)

    useEffect(() => {
        listarMisSolicitudes().then(setSolicitudes).catch((e) => setError(e.message))
    }, [recargarTick])

    return (
        <Seccion titulo="Mis solicitudes">
            <Mensaje texto={error} tipo="falla" />
            <ul className="lista">
                {solicitudes.map((s) => (
                    <li key={s.id}>
                        <div className="lista-principal">
                            <strong>{s.tallerNombre}</strong> <Badge estado={s.estado} />
                        </div>
                        <span className="detalle">Solicitada {fechaCorta(s.fechaSolicitud)}</span>
                        {s.comentario && <p className="detalle">Comentario del aprobador: {s.comentario}</p>}
                    </li>
                ))}
            </ul>
            {solicitudes.length === 0 && <Vacio>Aún no has solicitado participar en ningún taller.</Vacio>}
        </Seccion>
    )
}

export function SolicitudesPendientes({ onResuelta }) {
    const [solicitudes, setSolicitudes] = useState([])
    const [comentarios, setComentarios] = useState({})
    const [error, setError] = useState(null)

    const cargar = useCallback(() => {
        listarSolicitudesPendientes().then(setSolicitudes).catch((e) => setError(e.message))
    }, [])

    useEffect(() => { cargar() }, [cargar])

    async function resolver(id, accion) {
        try {
            const comentario = comentarios[id] || null
            if (accion === 'aprobar') await aprobarSolicitud(id, comentario)
            else await rechazarSolicitud(id, comentario)
            cargar()
            onResuelta()
        } catch (e) {
            setError(e.message)
        }
    }

    return (
        <Seccion titulo="Solicitudes pendientes de aprobación"
                 descripcion="Al aprobar se publica solicitud.aprobada (topic) y comprobante.inscripcion (direct).">
            <Mensaje texto={error} tipo="falla" />
            <ul className="lista">
                {solicitudes.map((s) => (
                    <li key={s.id}>
                        <div className="lista-principal">
                            <strong>{s.tallerNombre}</strong>
                            <span className="detalle">{s.solicitanteEmail} · {fechaCorta(s.fechaSolicitud)}</span>
                        </div>
                        <div className="botones">
                            <input placeholder="Comentario (opcional)" value={comentarios[s.id] ?? ''}
                                   onChange={(e) => setComentarios({ ...comentarios, [s.id]: e.target.value })} />
                            <button onClick={() => resolver(s.id, 'aprobar')}>Aprobar</button>
                            <button className="peligro" onClick={() => resolver(s.id, 'rechazar')}>Rechazar</button>
                        </div>
                    </li>
                ))}
            </ul>
            {solicitudes.length === 0 && <Vacio>No hay solicitudes pendientes.</Vacio>}
        </Seccion>
    )
}
