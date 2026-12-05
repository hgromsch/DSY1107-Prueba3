// Trigger "Pre Token Generation" V2 de Cognito: se ejecuta después de
// autenticar y justo antes de firmar los tokens. Es el único lugar del
// sistema donde se decide qué puede hacer cada usuario — el backend no
// tiene ningún "if" de roles (guía 1.3.11).
const SCOPES_POR_GRUPO = {
    solicitantes: ['talleres/read', 'solicitudes/create', 'notificaciones/read'],
    // EP5: los aprobadores ven la analítica en tiempo real y las alertas de ocupación.
    aprobadores: ['talleres/read', 'talleres/write', 'solicitudes/read', 'solicitudes/approve', 'analitica/read'],
    // EP3: administra RabbitMQ (rabbit-admin-ms) y revisa la auditoría de eventos.
    // EP5: además administra Kafka (kafka-admin-ms) y ve la analítica.
    administradores: ['talleres/read', 'solicitudes/read', 'mensajeria/admin', 'analitica/read', 'streaming/admin'],
};

export const handler = async (event) => {
    const grupos = event.request.groupConfiguration?.groupsToOverride ?? [];
    const scopes = [...new Set(grupos.flatMap((g) => SCOPES_POR_GRUPO[g] ?? []))];
    const email = event.request.userAttributes?.email;

    console.log(JSON.stringify({ usuario: event.request.userAttributes?.email, grupos, scopes }));

    event.response = {
        claimsAndScopeOverrideDetails: {
            accessTokenGeneration: {
                scopesToAdd: scopes,
                // El access token de Cognito no trae "email": se agrega para
                // que los microservicios registren el correo y no solo el sub.
                ...(email ? { claimsToAddOrOverride: { email } } : {}),
            },
        },
    };
    return event;
};
