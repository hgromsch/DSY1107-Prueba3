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
