import { useCallback, useEffect, useState } from 'react'
import { listarAuditoria } from '../api.js'
import { Mensaje, Seccion, Vacio } from './comunes.jsx'
import { fechaCorta } from '../formato.js'

export function Auditoria() {
    const [eventos, setEventos] = useState([])
    const [error, setError] = useState(null)

    const cargar = useCallback(() => {
        listarAuditoria().then(setEventos).catch((e) => setError(e.message))
    }, [])

    useEffect(() => { cargar() }, [cargar])

    return (
        <Seccion titulo="Auditoría de eventos"
                 descripcion='Todo lo que circula por el exchange topic talleres360.eventos (binding "#"), consumido por talleres-ms.'
                 acciones={<button className="secundario" onClick={cargar}>Actualizar</button>}>
            <Mensaje texto={error} tipo="falla" />
            <div className="tabla-contenedor">
                <table className="tabla">
                    <thead>
                        <tr><th>Recibido</th><th>Tipo</th><th>Origen</th><th>Exchange</th><th>Routing key</th></tr>
                    </thead>
                    <tbody>
                        {eventos.map((e) => (
                            <tr key={e.id}>
                                <td>{fechaCorta(e.recibidoEn)}</td>
                                <td><code>{e.tipo}</code></td>
                                <td>{e.origen}</td>
                                <td>{e.exchange}</td>
                                <td><code>{e.routingKey}</code></td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
            {eventos.length === 0 && <Vacio>Aún no se registran eventos.</Vacio>}
        </Seccion>
    )
}
