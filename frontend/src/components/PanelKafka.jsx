import { useCallback, useEffect, useState } from 'react'
import { kafka } from '../api.js'
import { Mensaje, Seccion, Vacio } from './comunes.jsx'
import { causaError, fechaCorta } from '../formato.js'

const TOPICO_VACIO = { nombre: '', particiones: 3, replicas: 3, cleanupPolicy: 'delete', retencionHoras: 168 }
const MENSAJE_VACIO = { topico: 'talleres360.solicitudes.eventos', clave: '1', valor: 'esto no es JSON', cantidad: 1 }
const RETENCION = (ms) => {
    if (ms == null) return '—'
    const h = Number(ms) / 3600000
    if (h < 0) return 'infinita'
    return h >= 24 ? `${(h / 24).toFixed(h % 24 ? 1 : 0)} d` : `${h} h`
}

/**
 * Consola de kafka-admin-ms (scope streaming/admin): clúster, tópicos con
 * sus particiones/réplicas/ISR y políticas, consumer groups con lag por
 * partición, y operaciones de administración.
 */
export function PanelKafka() {
    const [cluster, setCluster] = useState(null)
    const [topicos, setTopicos] = useState([])
    const [grupos, setGrupos] = useState([])
    const [topicoSel, setTopicoSel] = useState(null)
    const [detalle, setDetalle] = useState(null)
    const [mensajes, setMensajes] = useState([])
    const [grupoSel, setGrupoSel] = useState(null)
    const [detalleGrupo, setDetalleGrupo] = useState(null)
    const [error, setError] = useState(null)
    const [ok, setOk] = useState(null)
    const [nuevo, setNuevo] = useState(TOPICO_VACIO)
    const [mensaje, setMensaje] = useState(MENSAJE_VACIO)
    const [config, setConfig] = useState({ clave: 'retention.ms', valor: '' })

    const cargar = useCallback(() => {
        Promise.all([kafka.cluster(), kafka.topicos(), kafka.grupos()])
            .then(([c, t, g]) => { setCluster(c); setTopicos(t); setGrupos(g); setError(null) })
            .catch((e) => setError(e.message))
    }, [])

    const cargarTopico = useCallback((n) => {
        if (!n) return
        Promise.all([kafka.topico(n), kafka.mensajes(n, 8)])
            .then(([d, m]) => { setDetalle(d); setMensajes(m) })
            .catch((e) => setError(e.message))
    }, [])

    const cargarGrupo = useCallback((g) => {
        if (!g) return
        kafka.grupo(g).then(setDetalleGrupo).catch((e) => setError(e.message))
    }, [])

    useEffect(() => { cargar() }, [cargar])
    useEffect(() => { cargarTopico(topicoSel) }, [cargarTopico, topicoSel])
    useEffect(() => {
        cargarGrupo(grupoSel)
        if (!grupoSel) return undefined
        const id = setInterval(() => cargarGrupo(grupoSel), 3000)
        return () => clearInterval(id)
    }, [cargarGrupo, grupoSel])

    async function ejecutar(accion, exito) {
        setError(null)
        setOk(null)
        try {
            const r = await accion()
            setOk(exito(r))
            cargar()
            cargarTopico(topicoSel)
        } catch (e) {
            setError(e.message)
        }
    }

    const resumen = (r) => `${r.operacion} ${r.recurso}${r.detalle?.length ? ': ' + r.detalle.join(' · ') : ''}`
    const confirmar = (texto, accion) => { if (window.confirm(texto)) accion() }

    return (
        <>
            <Seccion titulo="Clúster Kafka"
                     descripcion="3 brokers coordinados por un ensemble de 3 Zookeeper. Datos del AdminClient (kafka-admin-ms)."
                     acciones={
                         <>
                             <button className="secundario" onClick={() => ejecutar(kafka.sincronizar,
                                 (r) => 'Política aplicada: ' + r.map((x) => `${x.recurso} ${x.operacion}`).join(' · '))}>Sincronizar política</button>
                             <button className="secundario" onClick={cargar}>Actualizar</button>
                         </>
                     }>
                <Mensaje texto={error} tipo="falla" />
                <Mensaje texto={ok} tipo="ok" />
                {cluster && (
                    <div className="nodos">
                        <div className="nodo nodo-cluster">
                            <span className="detalle">Clúster</span>
                            <strong>{cluster.clusterId}</strong>
                            <span className="detalle">{cluster.topicos} tópicos · {cluster.particiones} particiones</span>
                            <span className={cluster.particionesSubReplicadas ? 'alerta' : 'detalle'}>
                                {cluster.particionesSubReplicadas} sub-replicadas · {cluster.particionesSinLider} sin líder
                            </span>
                        </div>
                        {cluster.brokers.map((b) => (
                            <div key={b.id} className="nodo activo">
                                <span className="punto" />
                                <strong>broker {b.id}{b.controlador && <span className="corona" title="Controlador del clúster"> ★</span>}</strong>
                                <span className="detalle">{b.host}:{b.port}</span>
                                <span className="detalle">líder de {b.particionesLider} · {b.replicas} réplicas</span>
                            </div>
                        ))}
                    </div>
                )}
            </Seccion>

            <Seccion titulo={`Tópicos (${topicos.length})`} descripcion="Haz clic en un tópico para ver sus particiones, ISR, configuración y últimos mensajes.">
                <div className="tabla-contenedor">
                    <table className="tabla">
                        <thead>
                            <tr><th>Nombre</th><th>Part.</th><th>Répl.</th><th>Limpieza</th><th>Retención</th><th>min ISR</th><th>Mensajes</th><th /></tr>
                        </thead>
                        <tbody>
                            {topicos.map((t) => (
                                <tr key={t.nombre} className={`${t.nombre.endsWith('.DLT') ? 'fila-dlq' : ''} ${topicoSel === t.nombre ? 'seleccionada' : ''} clicable`}
                                    onClick={() => setTopicoSel(t.nombre)}>
                                    <td><code>{t.nombre}</code>{t.protegido && <span className="candado" title="Del sistema: no se puede eliminar">🔒</span>}</td>
                                    <td>{t.particiones}</td>
                                    <td>{t.replicas}{t.particionesSubReplicadas > 0 && <span className="alerta"> ⚠ {t.particionesSubReplicadas}</span>}</td>
                                    <td><span className={`tipo tipo-${t.cleanupPolicy}`}>{t.cleanupPolicy}</span></td>
                                    <td>{t.cleanupPolicy === 'compact' ? 'último por clave' : RETENCION(t.retentionMs)}</td>
                                    <td>{t.minInsyncReplicas}</td>
                                    <td className={t.mensajesRetenidos > 0 && t.nombre.endsWith('.DLT') ? 'alerta' : ''}>{t.mensajesRetenidos}</td>
                                    <td className="acciones-fila">
                                        {!t.protegido && (
                                            <button className="peligro" onClick={(e) => { e.stopPropagation(); confirmar(`¿Eliminar el tópico ${t.nombre}?`,
                                                () => ejecutar(() => kafka.eliminarTopico(t.nombre), resumen)) }}>Eliminar</button>
                                        )}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
                {topicos.length === 0 && <Vacio>Sin tópicos.</Vacio>}
            </Seccion>

            {detalle && (
                <Seccion titulo={detalle.nombre} descripcion={`Factor de replicación ${detalle.replicas}. El líder atiende lecturas y escrituras; el ISR son las réplicas al día.`}
                         acciones={<button className="secundario" onClick={() => { setTopicoSel(null); setDetalle(null) }}>Cerrar</button>}>
                    <div className="particiones-mapa">
                        {detalle.particiones.map((p) => (
                            <div key={p.id} className={`particion-tarjeta ${p.subReplicada ? 'sub' : ''}`}>
                                <strong>Partición {p.id}</strong>
                                <div className="replicas">
                                    {p.replicas.map((r) => (
                                        <span key={r} className={`replica ${r === p.lider ? 'lider' : ''} ${p.isr.includes(r) ? 'isr' : 'fuera'}`}
                                              title={r === p.lider ? 'Líder' : p.isr.includes(r) ? 'Seguidor en sincronía' : 'Fuera de ISR'}>
                                            B{r}
                                        </span>
                                    ))}
                                </div>
                                <span className="detalle">offsets {p.offsetInicio} → {p.offsetFin}</span>
                            </div>
                        ))}
                    </div>
                    <div className="dos-columnas">
                        <div>
                            <h3 className="subtitulo">Configuración</h3>
                            <table className="tabla compacta">
                                <tbody>
                                    {detalle.configuracion.map((c) => (
                                        <tr key={c.clave}>
                                            <td><code>{c.clave}</code></td>
                                            <td>{c.valor}</td>
                                            <td className="detalle">{c.origen === 'DYNAMIC_TOPIC_CONFIG' ? 'del tópico' : 'por defecto'}</td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                            <form className="formulario separado" onSubmit={(e) => { e.preventDefault(); ejecutar(
                                () => kafka.configurar(detalle.nombre, { establecer: { [config.clave]: config.valor } }), resumen) }}>
                                <div className="fila">
                                    <select value={config.clave} onChange={(e) => setConfig({ ...config, clave: e.target.value })}>
                                        {detalle.configuracion.filter((c) => c.editable).map((c) => <option key={c.clave}>{c.clave}</option>)}
                                    </select>
                                    <input placeholder="nuevo valor" value={config.valor} onChange={(e) => setConfig({ ...config, valor: e.target.value })} />
                                </div>
                                <div className="botones">
                                    <button type="submit">Modificar</button>
                                    <button type="button" className="secundario" onClick={() => ejecutar(
                                        () => kafka.configurar(detalle.nombre, { restablecer: [config.clave] }), resumen)}>Restablecer</button>
                                    <button type="button" className="secundario" onClick={() => ejecutar(
                                        () => kafka.particiones(detalle.nombre, detalle.particiones.length + 1), resumen)}>+1 partición</button>
                                </div>
                            </form>
                        </div>
                        <div>
                            <h3 className="subtitulo">Últimos mensajes</h3>
                            <ul className="lista compacta mensajes-kafka">
                                {mensajes.map((m) => (
                                    <li key={`${m.particion}-${m.offset}`}>
                                        <span className="detalle">P{m.particion}@{m.offset} · clave {m.clave ?? '∅'} · {fechaCorta(m.timestamp)}</span>
                                        <code className="payload">{m.valor}</code>
                                        {m.headers?.['kafka_dlt-exception-message'] && (
                                            <span className="alerta">
                                                ↳ desde {m.headers['kafka_dlt-original-topic']}-{m.headers['kafka_dlt-original-partition']}@{m.headers['kafka_dlt-original-offset']}: {causaError(m.headers['kafka_dlt-exception-message'])}
                                            </span>
                                        )}
                                    </li>
                                ))}
                            </ul>
                            {mensajes.length === 0 && <Vacio>El tópico está vacío.</Vacio>}
                        </div>
                    </div>
                </Seccion>
            )}

            <Seccion titulo={`Consumer groups (${grupos.length})`}
                     descripcion="Lag = mensajes que el grupo aún no procesa (offset final de la partición − offset confirmado).">
                <div className="tabla-contenedor">
                    <table className="tabla">
                        <thead><tr><th>Grupo</th><th>Estado</th><th>Consumidores</th><th>Tópicos</th><th>Lag</th><th /></tr></thead>
                        <tbody>
                            {grupos.map((g) => (
                                <tr key={g.grupo} className={`${grupoSel === g.grupo ? 'seleccionada' : ''} clicable`} onClick={() => setGrupoSel(g.grupo)}>
                                    <td><code>{g.grupo}</code></td>
                                    <td><span className={`estado-grupo eg-${g.estado.toLowerCase()}`}>{g.estado}</span></td>
                                    <td>{g.miembros}</td>
                                    <td className="detalle">{g.topicos.join(', ')}</td>
                                    <td className={g.lagTotal > 0 ? 'alerta' : ''}>{g.lagTotal}</td>
                                    <td className="acciones-fila">
                                        {g.miembros === 0 && (
                                            <>
                                                {g.topicos.map((t) => (
                                                    <button key={t} className="secundario" title={`Volver a leer ${t} desde el inicio`}
                                                            onClick={(e) => { e.stopPropagation(); confirmar(`¿Reprocesar ${t} desde el inicio con ${g.grupo}?`,
                                                                () => ejecutar(() => kafka.resetear(g.grupo, { topico: t, estrategia: 'EARLIEST' }), resumen)) }}>
                                                        Replay
                                                    </button>
                                                ))}
                                                <button className="peligro" onClick={(e) => { e.stopPropagation(); confirmar(`¿Eliminar el grupo ${g.grupo}?`,
                                                    () => ejecutar(() => kafka.eliminarGrupo(g.grupo), resumen)) }}>Eliminar</button>
                                            </>
                                        )}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
                {detalleGrupo && grupoSel && (
                    <div className="grupo-detalle">
                        <h3 className="subtitulo">{detalleGrupo.grupo} · {detalleGrupo.estrategiaAsignacion || 'sin asignador'} · coordinador broker {detalleGrupo.coordinador}</h3>
                        <table className="tabla compacta">
                            <thead><tr><th>Partición</th><th>Consumidor</th><th>Offset confirmado</th><th>Offset final</th><th>Lag</th></tr></thead>
                            <tbody>
                                {detalleGrupo.offsets.map((o) => (
                                    <tr key={`${o.topico}-${o.particion}`}>
                                        <td><code>{o.topico}-{o.particion}</code></td>
                                        <td className="detalle">{o.consumidor ?? '—'}</td>
                                        <td>{o.offsetConfirmado ?? '—'}</td>
                                        <td>{o.offsetFin}</td>
                                        <td className={o.lag > 0 ? 'alerta' : ''}>
                                            <div className="medidor lag"><div style={{ width: `${Math.min(100, o.lag * 10)}%` }} /></div>{o.lag}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </Seccion>

            <div className="dos-columnas">
                <Seccion titulo="Crear tópico">
                    <form className="formulario" onSubmit={(e) => { e.preventDefault(); ejecutar(() => kafka.crearTopico({
                        nombre: nuevo.nombre, particiones: Number(nuevo.particiones), replicas: Number(nuevo.replicas),
                        configuracion: { 'cleanup.policy': nuevo.cleanupPolicy, 'min.insync.replicas': nuevo.replicas > 1 ? '2' : '1',
                            ...(nuevo.cleanupPolicy === 'delete' ? { 'retention.ms': String(nuevo.retencionHoras * 3600000) } : {}) },
                    }), (r) => { setNuevo(TOPICO_VACIO); return resumen(r) }) }}>
                        <input required placeholder="nombre (ej: demo.pagos)" value={nuevo.nombre} onChange={(e) => setNuevo({ ...nuevo, nombre: e.target.value })} />
                        <div className="fila">
                            <label>Particiones<input type="number" min="1" max="30" value={nuevo.particiones} onChange={(e) => setNuevo({ ...nuevo, particiones: e.target.value })} /></label>
                            <label>Réplicas<input type="number" min="1" max="3" value={nuevo.replicas} onChange={(e) => setNuevo({ ...nuevo, replicas: e.target.value })} /></label>
                        </div>
                        <div className="fila">
                            <label>Limpieza
                                <select value={nuevo.cleanupPolicy} onChange={(e) => setNuevo({ ...nuevo, cleanupPolicy: e.target.value })}>
                                    <option value="delete">delete (por tiempo)</option>
                                    <option value="compact">compact (último por clave)</option>
                                </select>
                            </label>
                            <label>Retención (horas)<input type="number" min="1" disabled={nuevo.cleanupPolicy !== 'delete'} value={nuevo.retencionHoras}
                                                            onChange={(e) => setNuevo({ ...nuevo, retencionHoras: e.target.value })} /></label>
                        </div>
                        <button type="submit">Crear tópico</button>
                    </form>
                </Seccion>
                <Seccion titulo="Publicar mensaje de prueba"
                         descripcion="Un valor que no es JSON o un evento inválido es un error permanente: no se reintenta y va directo al Dead Letter Topic (los errores transitorios sí se reintentan 3 veces: 1 s, 2 s, 4 s).">
                    <form className="formulario" onSubmit={(e) => { e.preventDefault(); ejecutar(() => kafka.publicar({ ...mensaje, cantidad: Number(mensaje.cantidad) }),
                        (r) => `${r.length} mensaje(s) → ${r.map((p) => `P${p.particion}@${p.offset}`).join(', ')}`) }}>
                        <select value={mensaje.topico} onChange={(e) => setMensaje({ ...mensaje, topico: e.target.value })}>
                            {topicos.map((t) => <option key={t.nombre}>{t.nombre}</option>)}
                        </select>
                        <div className="fila">
                            <label>Clave<input value={mensaje.clave} onChange={(e) => setMensaje({ ...mensaje, clave: e.target.value })} /></label>
                            <label>Cantidad<input type="number" min="1" max="500" value={mensaje.cantidad} onChange={(e) => setMensaje({ ...mensaje, cantidad: e.target.value })} /></label>
                        </div>
                        <textarea rows="3" value={mensaje.valor} onChange={(e) => setMensaje({ ...mensaje, valor: e.target.value })} />
                        <button type="submit">Publicar</button>
                    </form>
                </Seccion>
            </div>
        </>
    )
}
