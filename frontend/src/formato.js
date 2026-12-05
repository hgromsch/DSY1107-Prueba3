/** Fecha y hora en formato chileno; '—' si el valor no existe. */
export function fechaCorta(iso) {
    if (!iso) return '—'
    return new Date(iso).toLocaleString('es-CL', { dateStyle: 'short', timeStyle: 'medium' })
}

/** Motivo legible de un error del DLT: sin el envoltorio de Spring ni el paquete de la clase. */
export function causaError(texto) {
    if (!texto) return ''
    const i = texto.indexOf('threw exception; ')
    return i >= 0 ? texto.slice(i + 'threw exception; '.length) : texto
}

export function claseCorta(fqcn) {
    return fqcn ? fqcn.slice(fqcn.lastIndexOf('.') + 1) : ''
}
