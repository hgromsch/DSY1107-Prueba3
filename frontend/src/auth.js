// Flujo OAuth2 Authorization Code + PKCE contra Amazon Cognito.
// La SPA es un cliente público (generate_secret = false en cognito.tf): no
// guarda ningún secreto, PKCE ocupa su lugar. Adaptado de la guía 1.2.9b al
// dominio de Talleres360 (solicitud/aprobación de participación).

const cfg = {
    dominio: import.meta.env.VITE_COGNITO_DOMAIN,
    clientId: import.meta.env.VITE_COGNITO_CLIENT_ID,
    redirectUri: import.meta.env.VITE_REDIRECT_URI,
    // openid es obligatorio en OIDC. Los scopes de "talleres" y "solicitudes"
    // NO se piden aquí: no están en allowed_oauth_scopes del cliente (adrede,
    // ver cognito.tf) y Cognito respondería invalid_scope en /authorize. Los
    // agrega el Lambda user-token-ms al access token según el grupo del
    // usuario, sin que el front los solicite.
    scopes: 'openid email profile aws.cognito.signin.user.admin',
}

export const config = cfg

/** Devuelve las claves de configuración que quedaron sin valor. */
export function configuracionIncompleta() {
    return Object.entries(cfg)
        .filter(([clave, valor]) => clave !== 'scopes' && !valor)
        .map(([clave]) => clave)
}

function base64Url(buffer) {
    return btoa(String.fromCharCode(...new Uint8Array(buffer)))
        .replace(/\+/g, '-')
        .replace(/\//g, '_')
        .replace(/=+$/, '')
}

function aleatorioBase64Url(bytes = 32) {
    const buffer = new Uint8Array(bytes)
    crypto.getRandomValues(buffer)
    return base64Url(buffer)
}

/** El challenge es el SHA-256 del verifier. Viaja en /authorize; el verifier no. */
async function calcularChallenge(verifier) {
    const hash = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))
    return base64Url(hash)
}

const CLAVE_VERIFIER = 'talleres360.pkce_verifier'
const CLAVE_STATE = 'talleres360.state'
const CLAVE_TOKENS = 'talleres360.tokens'

export async function login() {
    const verifier = aleatorioBase64Url()
    const challenge = await calcularChallenge(verifier)
    const state = aleatorioBase64Url(16)

    sessionStorage.setItem(CLAVE_VERIFIER, verifier)
    sessionStorage.setItem(CLAVE_STATE, state)

    const params = new URLSearchParams({
        response_type: 'code',
        client_id: cfg.clientId,
        redirect_uri: cfg.redirectUri,
        scope: cfg.scopes,
        state,
        code_challenge: challenge,
        code_challenge_method: 'S256',
    })
    window.location.assign(`${cfg.dominio}/oauth2/authorize?${params}`)
}

export function logout() {
    sessionStorage.removeItem(CLAVE_TOKENS)
    // Borrar el token local no cierra la sesión en el IDaaS: sin pasar por
    // /logout, el próximo login entra solo (SSO).
    const params = new URLSearchParams({
        client_id: cfg.clientId,
        logout_uri: cfg.redirectUri,
    })
    window.location.assign(`${cfg.dominio}/logout?${params}`)
}

export function getTokens() {
    const crudo = sessionStorage.getItem(CLAVE_TOKENS)
    return crudo ? JSON.parse(crudo) : null
}

export function getAccessToken() {
    return getTokens()?.access_token ?? null
}

export function getIdToken() {
    return getTokens()?.id_token ?? null
}

function limpiarUrl() {
    window.history.replaceState({}, document.title, window.location.pathname)
}

/** Canjea el ?code= de la URL por tokens en /oauth2/token. Se llama una vez al montar la app. */
export async function procesarRetorno() {
    const url = new URL(window.location.href)
    const code = url.searchParams.get('code')
    const state = url.searchParams.get('state')
    const error = url.searchParams.get('error')

    if (error) {
        limpiarUrl()
        throw new Error(`${error}: ${url.searchParams.get('error_description') ?? ''}`)
    }
    if (!code) return null

    if (state !== sessionStorage.getItem(CLAVE_STATE)) {
        limpiarUrl()
        throw new Error('El parámetro state no coincide. Se descarta la respuesta.')
    }
    const verifier = sessionStorage.getItem(CLAVE_VERIFIER)
    if (!verifier) {
        limpiarUrl()
        throw new Error('No hay code_verifier en esta pestaña. Vuelve a iniciar sesión.')
    }

    const respuesta = await fetch(`${cfg.dominio}/oauth2/token`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
            grant_type: 'authorization_code',
            client_id: cfg.clientId,
            code,
            redirect_uri: cfg.redirectUri,
            code_verifier: verifier,
        }),
    })
    const datos = await respuesta.json()
    limpiarUrl()
    sessionStorage.removeItem(CLAVE_VERIFIER)
    sessionStorage.removeItem(CLAVE_STATE)

    if (!respuesta.ok) {
        throw new Error(`/token respondió ${respuesta.status}: ${datos.error ?? 'error desconocido'}`)
    }
    sessionStorage.setItem(CLAVE_TOKENS, JSON.stringify(datos))
    return datos
}

/**
 * Decodifica el payload de un JWT. NO verifica la firma: eso lo hacen el API
 * Gateway y el backend con las claves públicas de /jwks. Aquí solo se lee
 * para mostrar los claims y decidir qué secciones de la UI mostrar.
 */
export function decodificarJwt(token) {
    if (!token) return null
    try {
        const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
        const bytes = Uint8Array.from(atob(payload), (c) => c.charCodeAt(0))
        return JSON.parse(new TextDecoder().decode(bytes))
    } catch {
        return null
    }
}

export function estaExpirado(token) {
    const exp = decodificarJwt(token)?.exp
    return exp ? exp * 1000 < Date.now() : true
}

/** Los scopes viajan SOLO en el access token, separados por espacio. */
export function tieneScope(scope) {
    const scopes = decodificarJwt(getAccessToken())?.scope ?? ''
    return scopes.split(' ').includes(scope)
}
