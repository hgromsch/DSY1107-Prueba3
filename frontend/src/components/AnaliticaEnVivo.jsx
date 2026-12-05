import { useCallback, useEffect, useRef, useState } from 'react'
import { analitica } from '../api.js'
import { Demanda, Mensaje, Seccion, Vacio } from './comunes.jsx'
import { causaError, claseCorta, fechaCorta } from '../formato.js'

const INTERVALO_MS = 3000

function Kpi({ titulo, valor, detalle, tono }) {
    return (
        <div className={`kpi ${tono ? `kpi-${tono}` : ''}`}>
            <span className="kpi-titulo">{titulo}</span>
            <strong className="kpi-valor">{valor}</strong>
            {detalle && <span className="detalle">{detalle}</span>}
        </div>
    )
}

/** Barras apiladas por minuto (creadas / aprobadas / rechazadas), en SVG sin librerías. */
function GraficoActividad({ datos }) {
    const ancho = 720
    const alto = 160
    const max = Math.max(1, ...datos.map((d) => d.creadas + d.aprobadas + d.rechazadas))
    const paso = ancho / Math.max(1, datos.length)
    const barra = Math.max(4, paso - 4)
    const y = (v) => (v / max) * (alto - 20)
    return (
        <svg className="grafico" viewBox={`0 0 ${ancho} ${alto}`} role="img" aria-label="Eventos por minuto">
            {datos.map((d, i) => {
                const x = i * paso + 2
                let base = alto
                const capas = [['creadas', d.creadas], ['aprobadas', d.aprobadas], ['rechazadas', d.rechazadas]]
                return (
                    <g key={d.minuto}>
                        <title>{`${new Date(d.minuto).toLocaleTimeString('es-CL', { hour: '2-digit', minute: '2-digit' })}: ${d.creadas} creadas, ${d.aprobadas} aprobadas, ${d.rechazadas} rechazadas`}</title>
                        {capas.map(([clase, v]) => {
                            if (!v) return null
                            const h = y(v)
                            base -= h
                            return <rect key={clase} className={`serie-${clase}`} x={x} y={base} width={barra} height={h} rx="2" />
                        })}
                    </g>
                )
            })}
            <text x="4" y="12" className="grafico-eje">{max} eventos/min</text>
        </svg>
    )
}

/**
 * Tablero alimentado por Kafka: analitica-ms consume el tópico
 * talleres360.solicitudes.eventos (3 consumidores del grupo
 * talleres360-analitica, uno por partición) y recalcula las métricas en cuanto
 * llega cada evento. La página consulta cada 3 s.
 */
export function AnaliticaEnVivo() {
    const [resumen, setResumen] = useState(null)
    const [talleres, setTalleres] = useState([])
    const [actividad, setActividad] = useState([])
    const [eventos, setEventos] = useState([])
    const [fallidos, setFallidos] = useState([])
    const [alertas, setAlertas] = useState([])
    const [error, setError] = useState(null)
    const [pausado, setPausado] = useState(false)
    const nuevos = useRef(new Set())
    const vistos = useRef(new Set())

    const cargar = useCallback(() => {
        Promise.all([analitica.resumen(), analitica.talleres(), analitica.actividad(30), analitica.eventos(15),
            analitica.fallidos(5), analitica.alertas().catch(() => [])])
            .then(([r, t, a, e, f, al]) => {
                nuevos.current = new Set(e.filter((x) => vistos.current.size > 0 && !vistos.current.has(x.eventoId)).map((x) => x.eventoId))
                e.forEach((x) => vistos.current.add(x.eventoId))
                setResumen(r); setTalleres(t); setActividad(a); setEventos(e); setFallidos(f); setAlertas(al.slice(0, 5))
                setError(null)
            })
            .catch((e) => setError(e.message))
    }, [])

    useEffect(() => {
        cargar()
        if (pausado) return undefined
        const id = setInterval(cargar, INTERVALO_MS)
        return () => clearInterval(id)
    }, [cargar, pausado])

    const totalParticiones = resumen?.particiones.reduce((s, p) => s + p.eventos, 0) || 0

    return (
        <>
            <Seccion titulo="Analítica en tiempo real"
                     descripcion="Métricas que analitica-ms calcula al consumir el tópico talleres360.solicitudes.eventos."
                     acciones={
                         <>
                             <span className={`en-vivo ${pausado ? 'pausado' : ''}`}>{pausado ? 'En pausa' : 'En vivo · 3 s'}</span>
                             <button className="secundario" onClick={() => setPausado(!pausado)}>{pausado ? 'Reanudar' : 'Pausar'}</button>
                         </>
                     }>
                <Mensaje texto={error} tipo="falla" />
                {resumen && (
                    <div className="kpis">
                        <Kpi titulo="Solicitudes" valor={resumen.solicitudes} detalle={`${resumen.pendientes} pendientes`} />
                        <Kpi titulo="Tasa de aprobación" valor={`${resumen.tasaAprobacionPct.toFixed(0)}%`}
                             detalle={`${resumen.aprobadas} aprobadas · ${resumen.rechazadas} rechazadas`} tono="ok" />
                        <Kpi titulo="Ocupación promedio" valor={`${resumen.ocupacionPromedioPct.toFixed(0)}%`}
                             detalle={`${resumen.talleresDemandaAlta} en alta demanda · ${resumen.talleresAgotados} agotados`} tono="acento" />
                        <Kpi titulo="Tiempo de resolución" valor={resumen.tiempoResolucionPromedioSeg != null ? `${(resumen.tiempoResolucionPromedioSeg / 60).toFixed(1)} min` : '—'}
                             detalle="de solicitud a decisión" />
                        <Kpi titulo="Latencia del stream" valor={resumen.latenciaPromedioMs != null ? `${resumen.latenciaPromedioMs.toFixed(0)} ms` : '—'}
                             detalle={`${resumen.eventosProcesados} eventos procesados`} />
                        <Kpi titulo="Dead Letter Topic" valor={resumen.eventosFallidos}
                             detalle="eventos rechazados" tono={resumen.eventosFallidos > 0 ? 'falla' : undefined} />
                    </div>
                )}
            </Seccion>

            <div className="dos-columnas">
                <Seccion titulo="Actividad (últimos 30 minutos)"
                         descripcion="Eventos por minuto: creadas, aprobadas y rechazadas.">
                    <GraficoActividad datos={actividad} />
                    <div className="leyenda">
                        <span><i className="serie-creadas" /> Creadas</span>
                        <span><i className="serie-aprobadas" /> Aprobadas</span>
                        <span><i className="serie-rechazadas" /> Rechazadas</span>
                    </div>
                </Seccion>
                <Seccion titulo="Reparto por partición"
                         descripcion="La clave del mensaje es el id del taller: el mismo taller siempre cae en la misma partición (orden garantizado).">
                    {resumen?.particiones.map((p) => (
                        <div key={p.particion} className="particion">
                            <span className="particion-nombre">P{p.particion}</span>
                            <div className="particion-barra">
                                <div style={{ width: `${totalParticiones ? (p.eventos / totalParticiones) * 100 : 0}%` }} />
                            </div>
                            <span className="detalle">{p.eventos} ev · {p.latenciaPromedioMs != null ? `${p.latenciaPromedioMs.toFixed(0)} ms` : '—'}</span>
                        </div>
                    ))}
                    {!resumen?.particiones.length && <Vacio>Aún no llegan eventos.</Vacio>}
                </Seccion>
            </div>

            <Seccion titulo="Demanda por taller"
                     descripcion="Cuando el nivel cambia, analitica-ms publica el estado en talleres360.ocupacion.talleres; talleres-ms lo muestra en el catálogo y notificaciones-ms alerta a los aprobadores.">
                <div className="tabla-contenedor">
                    <table className="tabla">
                        <thead>
                            <tr><th>Taller</th><th>Nivel</th><th>Ocupación</th><th>Demanda</th><th>Pend.</th><th>Aprob.</th><th>Rech.</th><th>Último evento</th></tr>
                        </thead>
                        <tbody>
                            {talleres.map((t) => (
                                <tr key={t.tallerId}>
                                    <td><strong>{t.tallerNombre}</strong> <span className="detalle">#{t.tallerId}</span></td>
                                    <td><Demanda nivel={t.nivelDemanda} /></td>
                                    <td>
                                        <div className="medidor"><div style={{ width: `${Math.min(100, t.ocupacionPct)}%` }} /></div>
                                        <span className="detalle">{t.ocupacionPct}% · {t.cuposTotales - t.cuposDisponibles}/{t.cuposTotales}</span>
                                    </td>
                                    <td>{t.demandaPct}%</td>
                                    <td>{t.pendientes}</td>
                                    <td>{t.aprobadas}</td>
                                    <td>{t.rechazadas}</td>
                                    <td className="detalle">{fechaCorta(t.ultimoEventoEn)}</td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
                {talleres.length === 0 && <Vacio>Sin datos todavía: crea o aprueba una solicitud.</Vacio>}
            </Seccion>

            <div className="dos-columnas">
                <Seccion titulo="Stream de eventos" descripcion="Últimos eventos consumidos: partición, offset y latencia (productor → consumidor).">
                    <ul className="lista compacta stream">
                        {eventos.map((e) => (
                            <li key={e.eventoId} className={nuevos.current.has(e.eventoId) ? 'nuevo' : ''}>
                                <span className={`tipo-evento te-${e.tipo.toLowerCase()}`}>{e.tipo.replace('SOLICITUD_', '').replace('_', ' ')}</span>
                                <span className="stream-texto">{e.tallerNombre}</span>
                                <code className="detalle">P{e.particion}@{e.offset}</code>
                                <span className="detalle">{e.latenciaMs} ms</span>
                            </li>
                        ))}
                    </ul>
                    {eventos.length === 0 && <Vacio>Sin eventos.</Vacio>}
                </Seccion>
                <Seccion titulo="Alertas de ocupación" descripcion="Creadas por notificaciones-ms (grupo talleres360-alertas-ocupacion).">
                    <ul className="lista compacta">
                        {alertas.map((a) => (
                            <li key={a.id} className="notificacion">
                                <span className="icono">{a.tipo === 'OCUPACION_AGOTADO' ? '⛔' : '🔥'}</span>
                                <div>
                                    <strong>{a.titulo}</strong>
                                    <p>{a.mensaje}</p>
                                    <span className="detalle">{fechaCorta(a.creadaEn)}</span>
                                </div>
                            </li>
                        ))}
                    </ul>
                    {alertas.length === 0 && <Vacio>Ningún taller ha llegado a demanda alta.</Vacio>}
                    {fallidos.length > 0 && (
                        <>
                            <h3 className="subtitulo">Últimos en el Dead Letter Topic</h3>
                            <ul className="lista compacta">
                                {fallidos.map((f) => (
                                    <li key={f.id} className="fallido">
                                        <code>{f.topicoOrigen}-{f.particionOrigen}@{f.offsetOrigen}</code>
                                        <span className="detalle">{claseCorta(f.tipoError)}: {causaError(f.mensajeError)}</span>
                                    </li>
                                ))}
                            </ul>
                        </>
                    )}
                </Seccion>
            </div>
        </>
    )
}
