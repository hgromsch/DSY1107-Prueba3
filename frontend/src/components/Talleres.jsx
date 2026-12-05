import { useCallback, useEffect, useState } from 'react'
import { crearTaller, listarTalleres } from '../api.js'
import { Demanda, Mensaje, Seccion } from './comunes.jsx'

export function ListaTalleres({ puedeSolicitar, onSolicitar, recargarTick }) {
    const [talleres, setTalleres] = useState([])
    const [error, setError] = useState(null)
    const [cargando, setCargando] = useState(true)

    const cargar = useCallback(() => {
        listarTalleres()
            .then(setTalleres)
            .catch((e) => setError(e.message))
            .finally(() => setCargando(false))
    }, [])

    useEffect(() => { cargar() }, [cargar, recargarTick])

    return (
        <Seccion titulo="Talleres disponibles" descripcion="Catálogo publicado por los aprobadores.">
            <Mensaje texto={error} tipo="falla" />
            {cargando && <p>Cargando…</p>}
            <div className="tarjetas">
                {talleres.map((t) => (
                    <article className="tarjeta" key={t.id}>
                        <div className="tarjeta-cabecera">
                            <span className="etiqueta">{t.categoria || 'General'}</span>
                            <Demanda nivel={t.nivelDemanda} pct={t.ocupacionPct} />
                        </div>
                        <h3>{t.nombre}</h3>
                        <p>{t.descripcion}</p>
                        <p className="detalle">📍 {t.lugar || 'Por definir'} · 📅 {t.fechaInicio || 'Por definir'}</p>
                        <div className="cupos">
                            <div className="cupos-barra">
                                <div style={{ width: `${(t.cuposDisponibles / t.cupos) * 100}%` }} />
                            </div>
                            <span>{t.cuposDisponibles}/{t.cupos} cupos</span>
                        </div>
                        {puedeSolicitar && (
                            <button disabled={t.cuposDisponibles <= 0} onClick={() => onSolicitar(t.id, cargar)}>
                                Solicitar participación
                            </button>
                        )}
                    </article>
                ))}
            </div>
        </Seccion>
    )
}

export function NuevoTaller({ onCreado }) {
    const vacio = { nombre: '', descripcion: '', categoria: '', cupos: 10, lugar: '', fechaInicio: '', fechaFin: '' }
    const [form, setForm] = useState(vacio)
    const [error, setError] = useState(null)
    const [ok, setOk] = useState(null)

    async function enviar(e) {
        e.preventDefault()
        setError(null)
        setOk(null)
        try {
            await crearTaller({ ...form, cupos: Number(form.cupos) })
            setOk('Taller creado: evento taller.publicado en RabbitMQ y TALLER_PUBLICADO en Kafka.')
            setForm(vacio)
            onCreado()
        } catch (e2) {
            setError(e2.message)
        }
    }

    const campo = (clave) => ({ value: form[clave], onChange: (e) => setForm({ ...form, [clave]: e.target.value }) })

    return (
        <Seccion titulo="Publicar un nuevo taller">
            <Mensaje texto={error} tipo="falla" />
            <Mensaje texto={ok} tipo="ok" />
            <form className="formulario" onSubmit={enviar}>
                <input required placeholder="Nombre" {...campo('nombre')} />
                <input placeholder="Categoría" {...campo('categoria')} />
                <textarea placeholder="Descripción" {...campo('descripcion')} />
                <input placeholder="Lugar" {...campo('lugar')} />
                <div className="fila">
                    <label>Cupos<input type="number" min="1" required {...campo('cupos')} /></label>
                    <label>Fecha inicio<input type="date" {...campo('fechaInicio')} /></label>
                    <label>Fecha fin<input type="date" {...campo('fechaFin')} /></label>
                </div>
                <button type="submit">Crear taller</button>
            </form>
        </Seccion>
    )
}
