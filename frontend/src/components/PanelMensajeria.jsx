import { useCallback, useEffect, useState } from 'react'
import { admin } from '../api.js'
import { Mensaje, Seccion, Vacio } from './comunes.jsx'

const COLA_VACIA = { nombre: '', tipo: 'QUORUM', maxEntregas: 3, conDlq: true, deadLetterExchange: 'talleres360.dlx' }
const EXCHANGE_VACIO = { nombre: '', tipo: 'DIRECT' }
const BINDING_VACIO = { exchange: '', cola: '', routingKey: '' }
const MENSAJE_VACIO = { exchange: 'talleres360.eventos', routingKey: 'solicitud.creada', payload: 'mensaje inválido de prueba' }

function useFormulario(inicial) {
    const [valores, setValores] = useState(inicial)
    const campo = (clave) => ({ value: valores[clave] ?? '', onChange: (e) => setValores({ ...valores, [clave]: e.target.value }) })
    return [valores, setValores, campo]
}

/**
 * Consola del microservicio rabbit-admin-ms: estado del clúster y CRUD de
 * colas, exchanges y bindings. Solo la ve quien tiene el scope mensajeria/admin.
 */
export function PanelMensajeria() {
    const [cluster, setCluster] = useState(null)
    const [colas, setColas] = useState([])
    const [exchanges, setExchanges] = useState([])
    const [bindings, setBindings] = useState([])
    const [error, setError] = useState(null)
    const [ok, setOk] = useState(null)
    const [cola, setCola, campoCola] = useFormulario(COLA_VACIA)
    const [exchange, setExchange, campoExchange] = useFormulario(EXCHANGE_VACIO)
    const [binding, setBinding, campoBinding] = useFormulario(BINDING_VACIO)
    const [mensaje, , campoMensaje] = useFormulario(MENSAJE_VACIO)

    const cargar = useCallback(() => {
        Promise.all([admin.cluster(), admin.colas(), admin.exchanges(), admin.bindings()])
            .then(([c, q, e, b]) => { setCluster(c); setColas(q); setExchanges(e); setBindings(b) })
            .catch((e) => setError(e.message))
    }, [])

    useEffect(() => { cargar() }, [cargar])

    async function ejecutar(accion, exito) {
        setError(null)
        setOk(null)
        try {
            const r = await accion()
            setOk(exito(r))
            cargar()
            // Las estadísticas de la API de management se actualizan cada ~5 s.
            setTimeout(cargar, 5500)
        } catch (e) {
            setError(e.message)
        }
    }

    const propios = exchanges.filter((e) => !e.nombre.startsWith('amq.'))
    const protegidos = new Set([...colas.filter((q) => q.protegida).map((q) => q.nombre),
        ...exchanges.filter((e) => e.protegido).map((e) => e.nombre)])
    const resumen = (r) => `${r.operacion}: ${r.detalle} (${r.recursos.join(', ')})`
    const confirmar = (texto, accion) => { if (window.confirm(texto)) accion() }

    return (
        <>
            <Seccion titulo="Clúster RabbitMQ"
                     descripcion="Datos de la API de management, obtenidos por rabbit-admin-ms."
                     acciones={<button className="secundario" onClick={cargar}>Actualizar</button>}>
                <Mensaje texto={error} tipo="falla" />
                <Mensaje texto={ok} tipo="ok" />
                {cluster && (
                    <div className="nodos">
                        <div className="nodo nodo-cluster">
                            <span className="detalle">Clúster</span>
                            <strong>{cluster.nombreCluster}</strong>
                            <span className="detalle">RabbitMQ {cluster.versionRabbitMq}</span>
                        </div>
                        {cluster.nodos.map((n) => (
                            <div key={n.nombre} className={`nodo ${n.activo ? 'activo' : 'caido'}`}>
                                <span className="punto" />
                                <strong>{n.nombre}</strong>
                                <span className="detalle">{n.tipo} · {n.activo ? 'running' : 'detenido'} · {(n.memoriaUsadaBytes / 1048576).toFixed(0)} MB</span>
                            </div>
                        ))}
                    </div>
                )}
            </Seccion>

            <Seccion titulo={`Colas (${colas.length})`}>
                <div className="tabla-contenedor">
                    <table className="tabla">
                        <thead>
                            <tr><th>Nombre</th><th>Tipo</th><th>Mensajes</th><th>Consumidores</th><th>Líder · réplicas</th><th>DLX</th><th /></tr>
                        </thead>
                        <tbody>
                            {colas.map((q) => (
                                <tr key={q.nombre} className={q.nombre.endsWith('.dlq') ? 'fila-dlq' : ''}>
                                    <td><code>{q.nombre}</code>{q.protegida && <span className="candado" title="Protegida">🔒</span>}</td>
                                    <td>{q.tipo}</td>
                                    <td className={q.mensajes > 0 && q.nombre.endsWith('.dlq') ? 'alerta' : ''}>{q.mensajes}</td>
                                    <td>{q.consumidores}</td>
                                    <td className="detalle">{q.nodoLider?.replace('rabbit@', '')} · {q.miembros.length}</td>
                                    <td className="detalle">{q.argumentos?.['x-dead-letter-exchange'] ?? '—'}</td>
                                    <td className="acciones-fila">
                                        {q.nombre.endsWith('.dlq') && q.mensajes > 0 && (
                                            <button className="secundario" onClick={() => ejecutar(() => admin.reprocesarDlq(q.nombre), resumen)}>Reprocesar</button>
                                        )}
                                        <button className="secundario" onClick={() => confirmar(`¿Purgar ${q.nombre}?`, () => ejecutar(() => admin.purgarCola(q.nombre), resumen))}>Purgar</button>
                                        {!q.protegida && (
                                            <button className="peligro" onClick={() => confirmar(`¿Eliminar ${q.nombre}?`, () => ejecutar(() => admin.eliminarCola(q.nombre), resumen))}>Eliminar</button>
                                        )}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
                {colas.length === 0 && <Vacio>Sin colas.</Vacio>}
            </Seccion>

            <div className="dos-columnas">
                <Seccion titulo={`Exchanges (${propios.length})`}>
                    <ul className="lista compacta">
                        {propios.map((e) => (
                            <li key={e.nombre} className="lista-principal">
                                <span><code>{e.nombre}</code> <span className={`tipo tipo-${e.tipo}`}>{e.tipo}</span>{e.protegido && ' 🔒'}</span>
                                {!e.protegido && (
                                    <button className="peligro mini" onClick={() => confirmar(`¿Eliminar ${e.nombre}?`, () => ejecutar(() => admin.eliminarExchange(e.nombre), resumen))}>✕</button>
                                )}
                            </li>
                        ))}
                    </ul>
                </Seccion>
                <Seccion titulo={`Bindings (${bindings.length})`}>
                    <ul className="lista compacta">
                        {bindings.map((b) => (
                            <li key={`${b.exchange}|${b.destino}|${b.routingKey}`} className="lista-principal">
                                <span className="binding"><code>{b.exchange}</code> → <code>{b.destino}</code> <span className="rk">{b.routingKey || '(vacía)'}</span></span>
                                {protegidos.has(b.exchange) && protegidos.has(b.destino) ? <span title="Protegido">🔒</span> : <button className="peligro mini" title="Eliminar binding"
                                        onClick={() => confirmar(`¿Eliminar binding ${b.exchange} → ${b.destino}?`,
                                            () => ejecutar(() => admin.eliminarBinding({ exchange: b.exchange, cola: b.destino, routingKey: b.routingKey }), resumen))}>✕</button>}
                            </li>
                        ))}
                    </ul>
                </Seccion>
            </div>

            <div className="dos-columnas">
                <Seccion titulo="Crear cola">
                    <form className="formulario" onSubmit={(e) => { e.preventDefault(); ejecutar(() => admin.crearCola({
                        ...cola, maxEntregas: cola.tipo === 'QUORUM' && cola.maxEntregas ? Number(cola.maxEntregas) : null,
                    }), (r) => { setCola(COLA_VACIA); return resumen(r) }) }}>
                        <input placeholder="nombre (ej: demo.pagos)" {...campoCola('nombre')} />
                        <div className="fila">
                            <label>Tipo
                                <select {...campoCola('tipo')}><option>QUORUM</option><option>CLASSIC</option></select>
                            </label>
                            <label>Máx. entregas<input type="number" min="1" {...campoCola('maxEntregas')} disabled={cola.tipo !== 'QUORUM'} /></label>
                        </div>
                        <label className="check">
                            <input type="checkbox" checked={cola.conDlq} onChange={(e) => setCola({ ...cola, conDlq: e.target.checked })} />
                            Crear también su DLQ (&lt;nombre&gt;.dlq)
                        </label>
                        {cola.conDlq && <input placeholder="dead-letter exchange" {...campoCola('deadLetterExchange')} />}
                        <button type="submit">Crear cola</button>
                    </form>
                </Seccion>
                <Seccion titulo="Crear exchange y binding">
                    <form className="formulario" onSubmit={(e) => { e.preventDefault(); ejecutar(() => admin.crearExchange(exchange), (r) => { setExchange(EXCHANGE_VACIO); return resumen(r) }) }}>
                        <div className="fila">
                            <input placeholder="nombre del exchange" {...campoExchange('nombre')} />
                            <select {...campoExchange('tipo')}><option>DIRECT</option><option>TOPIC</option><option>FANOUT</option><option>HEADERS</option></select>
                        </div>
                        <button type="submit">Crear exchange</button>
                    </form>
                    <form className="formulario separado" onSubmit={(e) => { e.preventDefault(); ejecutar(() => admin.crearBinding(binding), (r) => { setBinding(BINDING_VACIO); return resumen(r) }) }}>
                        <input placeholder="exchange" {...campoBinding('exchange')} />
                        <input placeholder="cola" {...campoBinding('cola')} />
                        <input placeholder="routing key (ej: pago.#)" {...campoBinding('routingKey')} />
                        <button type="submit">Crear binding</button>
                    </form>
                </Seccion>
            </div>

            <Seccion titulo="Publicar mensaje de prueba"
                     descripcion="Un payload que no es JSON válido termina en la DLQ de cada cola destino; una routing key sin binding termina en talleres360.no-enrutables.dlq.">
                <form className="formulario ancho" onSubmit={(e) => { e.preventDefault(); ejecutar(() => admin.publicar(mensaje),
                    (r) => `Mensaje ${r.messageId} → confirmado=${r.confirmado}, enrutado=${r.enrutado}${r.enrutado ? '' : ' (enviado a la DLQ de no enrutables)'}`) }}>
                    <div className="fila">
                        <input placeholder="exchange" {...campoMensaje('exchange')} />
                        <input placeholder="routing key" {...campoMensaje('routingKey')} />
                    </div>
                    <textarea rows="3" placeholder="payload" {...campoMensaje('payload')} />
                    <button type="submit">Publicar</button>
                </form>
            </Seccion>
        </>
    )
}
