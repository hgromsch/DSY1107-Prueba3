const ESTADO_LABEL = {
    PENDIENTE: 'Pendiente',
    APROBADA: 'Aprobada',
    RECHAZADA: 'Rechazada',
}

export function Badge({ estado }) {
    return <span className={`badge badge-${estado.toLowerCase()}`}>{ESTADO_LABEL[estado] ?? estado}</span>
}

export function Mensaje({ texto, tipo = 'info' }) {
    if (!texto) return null
    return <p className={`mensaje mensaje-${tipo}`} role={tipo === 'falla' ? 'alert' : 'status'}>{texto}</p>
}

export function Seccion({ titulo, descripcion, acciones, children }) {
    return (
        <section className="seccion">
            <div className="seccion-cabecera">
                <div>
                    <h2>{titulo}</h2>
                    {descripcion && <p className="seccion-descripcion">{descripcion}</p>}
                </div>
                {acciones && <div className="seccion-acciones">{acciones}</div>}
            </div>
            {children}
        </section>
    )
}

export function Vacio({ children }) {
    return <p className="vacio">{children}</p>
}

const DEMANDA = {
    BAJA: { texto: 'Demanda baja', icono: '○' },
    MEDIA: { texto: 'Demanda media', icono: '◐' },
    ALTA: { texto: 'Alta demanda', icono: '🔥' },
    AGOTADO: { texto: 'Agotado', icono: '⛔' },
}

/** Nivel de demanda calculado por analitica-ms y recibido por Kafka. */
export function Demanda({ nivel, pct }) {
    if (!nivel) return null
    const d = DEMANDA[nivel] ?? { texto: nivel, icono: '•' }
    return (
        <span className={`demanda demanda-${nivel.toLowerCase()}`} title={pct != null ? `Ocupación ${pct}%` : undefined}>
            {d.icono} {d.texto}
        </span>
    )
}
