/** Fecha y hora en formato chileno; '—' si el valor no existe. */
export function fechaCorta(iso) {
    if (!iso) return '—'
    return new Date(iso).toLocaleString('es-CL', { dateStyle: 'short', timeStyle: 'medium' })
}
