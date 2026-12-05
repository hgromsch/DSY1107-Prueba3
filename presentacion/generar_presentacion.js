// Genera presentacion/PRESENTACION_EP6_Heinrich_Gromsch.pptx (EP6 DSY1107) con las capturas reales de informe/img.
// Uso: NODE_PATH=<node_modules con pptxgenjs, react, react-dom, react-icons y sharp> node presentacion/generar_presentacion.js [ruta apply_theme.js]
const fs = require('fs');
const path = require('path');
const pptxgen = require('pptxgenjs');
const React = require('react');
const RDS = require('react-dom/server');
const sharp = require('sharp');
const fa = require('react-icons/fa');

const IMG = path.join(__dirname, '..', 'informe', 'img');
const SALIDA = path.join(__dirname, 'PRESENTACION_EP6_Heinrich_Gromsch.pptx');
const APPLY_THEME = process.argv[2];

const THEME = {
    name: 'Talleres360 Streaming',
    headFontFace: 'Arial',
    bodyFontFace: 'Calibri',
    colors: {
        dk1: '0E1222', lt1: 'FFFFFF', dk2: '1C2340', lt2: 'C9D0E6',
        accent1: 'FF6B35', accent2: '2EC4B6', accent3: 'FFC145', accent4: '7B8CFF', accent5: 'EF476F', accent6: '8D96B5',
        hlink: '7B8CFF', folHlink: '8D96B5',
    },
};
const HEX = THEME.colors;

const pres = new pptxgen();
pres.layout = 'LAYOUT_WIDE'; // 13.333 x 7.5
pres.author = 'Heinrich Werner Gromsch Sanz';
pres.title = 'Talleres360 + Apache Kafka — EP6 DSY1107';
pres.theme = { headFontFace: THEME.headFontFace, bodyFontFace: THEME.bodyFontFace };
const C = pres.SchemeColor;

// ---------- layouts ----------
const FONDO = { color: HEX.dk1 };
pres.defineSlideMaster({
    title: 'PORTADA', background: FONDO,
    objects: [
        { placeholder: { options: { name: 'kicker', type: 'body', x: 0.8, y: 1.25, w: 11.5, h: 0.45, fontSize: 16, bold: true, color: C.accent1, charSpacing: 3, margin: 0 }, text: '' } },
        { placeholder: { options: { name: 'title', type: 'title', x: 0.8, y: 1.75, w: 11.7, h: 1.5, fontSize: 54, bold: true, color: C.background1, align: 'left', valign: 'top', margin: 0 }, text: '' } },
        { placeholder: { options: { name: 'body', type: 'body', x: 0.8, y: 3.25, w: 8.6, h: 1.2, fontSize: 22, color: C.background2, align: 'left', valign: 'top', margin: 0 }, text: '' } },
    ],
});
pres.defineSlideMaster({
    title: 'CONTENIDO', background: FONDO,
    objects: [
        { placeholder: { options: { name: 'kicker', type: 'body', x: 0.6, y: 0.38, w: 9.0, h: 0.32, fontSize: 12, bold: true, color: C.accent1, charSpacing: 3, margin: 0 }, text: '' } },
        { placeholder: { options: { name: 'title', type: 'title', x: 0.6, y: 0.7, w: 12.1, h: 0.75, fontSize: 34, bold: true, color: C.background1, align: 'left', valign: 'middle', margin: 0 }, text: '' } },
        { text: { text: 'Talleres360 + Apache Kafka · DSY1107 · Heinrich Gromsch', options: { x: 0.6, y: 7.02, w: 8, h: 0.3, fontSize: 10, color: C.accent6, margin: 0 } } },
    ],
    slideNumber: { x: 12.2, y: 7.02, w: 0.5, h: 0.3, fontSize: 10, color: HEX.accent6, align: 'right' },
});

// ---------- utilidades ----------
function dimsPng(f) { const b = fs.readFileSync(f); return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) }; }
const sombra = () => ({ type: 'outer', color: '000000', opacity: 0.45, blur: 10, offset: 4, angle: 90 });

/** Imagen ajustada dentro de una caja, centrada, sobre un marco blanco redondeado con sombra. Devuelve el rectángulo usado. */
function captura(s, archivo, x, y, w, h, { alinear = 'centro', alt = '', marco = true } = {}) {
    const f = path.join(IMG, archivo); const d = dimsPng(f);
    const pad = marco ? 0.07 : 0;
    let iw = w - 2 * pad, ih = iw * d.h / d.w;
    if (ih > h - 2 * pad) { ih = h - 2 * pad; iw = ih * d.w / d.h; }
    const fw = iw + 2 * pad, fh = ih + 2 * pad;
    const fx = alinear === 'izq' ? x : alinear === 'der' ? x + w - fw : x + (w - fw) / 2;
    const fy = y + (h - fh) / 2;
    if (marco) s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: fx, y: fy, w: fw, h: fh, rectRadius: 0.08, fill: { color: C.background1 }, line: { type: 'none' }, shadow: sombra(), objectName: 'marco ' + archivo });
    s.addImage({ path: f, x: fx + pad, y: fy + pad, w: iw, h: ih, altText: alt || archivo, objectName: archivo });
    return { x: fx, y: fy, w: fw, h: fh };
}
function tarjeta(s, x, y, w, h, nombre, color = C.text2) {
    s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y, w, h, rectRadius: 0.1, fill: { color }, line: { type: 'none' }, objectName: nombre });
}
function texto(s, t, o) { s.addText(t, { isTextBox: true, fontSize: 14, color: C.background1, valign: 'top', margin: 0, ...o }); }
function leyenda(s, t, x, y, w) { texto(s, t, { x, y, w, h: 0.3, fontSize: 11, italic: true, color: C.accent6 }); }

const iconos = {};
async function icono(nombre) {
    if (!iconos[nombre]) {
        const svg = RDS.renderToStaticMarkup(React.createElement(fa[nombre], { color: '#FFFFFF', size: 256 }));
        const png = await sharp(Buffer.from(svg)).resize(256, 256, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } }).png().toBuffer();
        iconos[nombre] = 'image/png;base64,' + png.toString('base64');
    }
    return iconos[nombre];
}
/** Motivo: ícono blanco dentro de un círculo de color. */
async function circulo(s, nombre, x, y, d = 0.62, color = C.accent1) {
    s.addShape(pres.shapes.OVAL, { x, y, w: d, h: d, fill: { color }, line: { type: 'none' }, objectName: 'círculo ' + nombre });
    const m = d * 0.24;
    s.addImage({ data: await icono(nombre), x: x + m, y: y + m, w: d - 2 * m, h: d - 2 * m, altText: nombre, objectName: 'ícono ' + nombre });
}
function numero(s, n, x, y, d = 0.46, color = C.accent1) {
    s.addShape(pres.shapes.OVAL, { x, y, w: d, h: d, fill: { color }, line: { type: 'none' }, objectName: 'paso ' + n });
    texto(s, String(n), { x, y, w: d, h: d, fontSize: 16, bold: true, align: 'center', valign: 'middle' });
}
/** Filas ícono + título + descripción. */
async function filas(s, items, x, y, w, alto, { d = 0.62 } = {}) {
    for (let i = 0; i < items.length; i++) {
        const [ic, t, desc, color] = items[i]; const yy = y + i * alto;
        await circulo(s, ic, x, yy, d, color || C.accent1);
        texto(s, [{ text: t, options: { bold: true, fontSize: 16, breakLine: true } }, { text: desc, options: { fontSize: 14, color: C.background2 } }],
            { x: x + d + 0.25, y: yy - 0.03, w: w - d - 0.25, h: alto - 0.1, paraSpaceAfter: 3 });
    }
}
function nueva(kicker, titulo, seccion) {
    const s = pres.addSlide({ masterName: 'CONTENIDO', sectionTitle: seccion });
    s.addText(kicker, { placeholder: 'kicker' });
    s.addText(titulo, { placeholder: 'title' });
    return s;
}

(async () => {
    // ===== 1. Portada =====
    pres.addSection({ title: 'Introducción' });
    let s = pres.addSlide({ masterName: 'PORTADA', sectionTitle: 'Introducción' });
    s.addText('DSY1107 · DESARROLLO CLOUD NATIVE I · EP6', { placeholder: 'kicker' });
    s.addText('Talleres360 + Apache Kafka', { placeholder: 'title' });
    s.addText('Eventos en tiempo real en AWS: 3 Zookeeper + 3 brokers, Kafka UI, administración por API y seguridad con Cognito', { placeholder: 'body' });
    // motivo: 3 particiones como carriles de un log
    const colores = [C.accent1, C.accent2, C.accent4];
    for (let p = 0; p < 3; p++) {
        const y = 4.85 + p * 0.55;
        texto(s, `P${p}`, { x: 6.7, y, w: 0.5, h: 0.4, fontSize: 14, bold: true, color: C.accent6, valign: 'middle' });
        const n = [9, 7, 8][p];
        for (let k = 0; k < n; k++) {
            s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: 7.25 + k * 0.62, y, w: 0.52, h: 0.4, rectRadius: 0.08, fill: { color: colores[p], transparency: k === n - 1 ? 0 : 55 - k * 5 }, line: { type: 'none' }, objectName: `mensaje P${p}-${k}` });
        }
    }
    texto(s, [{ text: 'Heinrich Werner Gromsch Sanz', options: { bold: true, fontSize: 18, breakLine: true } },
        { text: 'Presentación individual · diciembre 2026', options: { fontSize: 14, color: C.accent6, breakLine: true } },
        { text: 'github.com/hgromsch/DSY1107-Prueba3', options: { fontSize: 14, color: C.accent2, hyperlink: { url: 'https://github.com/hgromsch/DSY1107-Prueba3' } } }],
    { x: 0.8, y: 5.0, w: 5.6, h: 1.4 });
    s.addNotes('[0:00–0:20] Hola, soy Heinrich Gromsch. Les presento Talleres360, el sistema de solicitud de talleres de las evaluaciones anteriores, ahora con Apache Kafka. Todo lo que van a ver está desplegado de verdad en AWS Academy y el código está en el repositorio de GitHub que aparece en pantalla.');

    // ===== 2. Qué resuelve =====
    s = nueva('EL PROBLEMA Y LOS CASOS DE USO', 'Saber la demanda de cada taller en tiempo real', 'Introducción');
    await filas(s, [
        ['FaChartLine', 'Analítica en vivo', 'Cada solicitud, aprobación o rechazo es un evento: analitica-ms recalcula ocupación y demanda al instante.'],
        ['FaFire', 'Catálogo que reacciona', 'El nivel de demanda (baja → media → alta → agotado) aparece en el catálogo sin que nadie lo actualice.'],
        ['FaBell', 'Alertas a los aprobadores', 'Cuando un taller pasa a ALTA o AGOTADO, notificaciones-ms avisa desde su propio consumer group.'],
        ['FaHistory', 'Historia reprocesable', 'Los eventos se guardan 7 días: si cambia la fórmula, se recalcula todo desde el principio.'],
    ], 0.6, 1.75, 6.6, 1.2);
    tarjeta(s, 7.6, 1.75, 5.1, 4.75, 'comparación RabbitMQ vs Kafka');
    texto(s, 'Cada herramienta donde conviene', { x: 7.9, y: 1.95, w: 4.6, h: 0.4, fontSize: 18, bold: true });
    texto(s, [{ text: 'RabbitMQ (se mantiene)', options: { bold: true, color: C.accent3, breakLine: true } },
        { text: 'Tareas puntuales: notificar, emitir el comprobante, auditar. Un mensaje, un consumidor, y se borra al confirmarse.', options: { color: C.background2, breakLine: true } },
        { text: ' ', options: { fontSize: 8, breakLine: true } },
        { text: 'Kafka (nuevo)', options: { bold: true, color: C.accent1, breakLine: true } },
        { text: 'Un stream de hechos: varios consumidores leen el mismo evento, cada uno con su offset; orden por taller y estado compacto.', options: { color: C.background2 } }],
    { x: 7.9, y: 2.5, w: 4.6, h: 3.0, fontSize: 15, paraSpaceAfter: 4 });
    texto(s, '2 tópicos · 4 consumer groups · 3 × 3', { x: 7.9, y: 5.75, w: 4.6, h: 0.5, fontSize: 18, bold: true, color: C.accent2, valign: 'middle' });
    s.addNotes('[0:20–0:55] El problema: con solo RabbitMQ sabíamos procesar tareas puntuales, pero no sabíamos en tiempo real cuánta demanda tenía cada taller. Kafka resuelve cuatro casos de uso: analítica en vivo, un catálogo que muestra la demanda, alertas a los aprobadores cuando un taller se llena y la posibilidad de reprocesar la historia. RabbitMQ no se reemplaza: sigue con las tareas puntuales; Kafka agrega un stream de hechos que leen varios consumidores, cada uno a su ritmo.');

    // ===== 3. Arquitectura =====
    pres.addSection({ title: 'Plataforma' });
    s = nueva('ARQUITECTURA', 'Arquitectura desplegada en AWS', 'Plataforma');
    captura(s, 'diagrama-arquitectura.png', 0.6, 1.65, 8.9, 5.1, { alinear: 'izq', alt: 'Diagrama de arquitectura de Talleres360 en AWS' });
    const chips = [
        ['FaUserShield', 'IDaaS', 'Cognito · OAuth2/OIDC + PKCE'],
        ['FaDoorOpen', 'API Manager', 'API Gateway · JWT + scope'],
        ['FaCubes', 'Cómputo', '5 microservicios en ECS Fargate'],
        ['FaStream', 'Mensajería', 'Kafka y RabbitMQ en EC2'],
        ['FaCode', 'IaC + CI', 'Terraform · GitHub Actions'],
    ];
    for (let i = 0; i < chips.length; i++) {
        const y = 1.75 + i * 1.0;
        await circulo(s, chips[i][0], 9.85, y, 0.56, i === 3 ? C.accent1 : C.accent4);
        texto(s, [{ text: chips[i][1], options: { bold: true, fontSize: 15, breakLine: true } }, { text: chips[i][2], options: { fontSize: 13, color: C.background2 } }], { x: 10.55, y: y - 0.04, w: 2.2, h: 0.9 });
    }
    s.addNotes('[0:55–1:35] La arquitectura completa está en AWS y la crea Terraform. El usuario entra al frontend React en Amplify y se autentica con Cognito, que es el IDaaS, usando OAuth 2 con PKCE. Las llamadas pasan por API Gateway, que es el API Manager: valida el JWT y el scope de cada ruta. Detrás hay cinco microservicios Spring Boot en ECS Fargate, la base PostgreSQL en RDS, el clúster RabbitMQ de dos nodos y, en naranjo, lo nuevo: la EC2 con Kafka, el microservicio de analítica y el administrador de Kafka.');

    // ===== 4. Seguridad =====
    s = nueva('SEGURIDAD', 'Cognito + API Gateway + JWT con scopes', 'Plataforma');
    captura(s, 'cognito-login.png', 0.6, 1.7, 3.4, 2.9, { alt: 'Hosted UI de Cognito' });
    const pasos = ['Login en la Hosted UI (Authorization Code + PKCE)', 'Cognito emite un JWT; una Lambda agrega los scopes del grupo', 'API Gateway valida firma, emisor, expiración y scope', 'Spring Security repite la validación con @PreAuthorize'];
    pasos.forEach((p, i) => { numero(s, i + 1, 0.6, 4.85 + i * 0.5, 0.36); texto(s, p, { x: 1.1, y: 4.85 + i * 0.5, w: 3.1, h: 0.45, fontSize: 12, valign: 'middle' }); });
    captura(s, 'term-seguridad-jwt.png', 4.5, 1.7, 8.2, 3.0, { alinear: 'izq', alt: 'Scopes por grupo y respuestas 200, 403 y 401' });
    const grupos = [['solicitantes', 'solicitar y ver el catálogo', C.accent2, 'talleres/read · solicitudes/create · notificaciones/read'], ['aprobadores', '+ aprobar y ver la analítica', C.accent3, '+ talleres/write · solicitudes/approve · analitica/read'], ['administradores', '+ paneles RabbitMQ y Kafka', C.accent1, '+ mensajeria/admin · streaming/admin']];
    grupos.forEach(([g, d, col, sc], i) => {
        const x = 4.5 + i * 2.8;
        tarjeta(s, x, 5.0, 2.6, 1.55, 'grupo ' + g);
        texto(s, [{ text: g, options: { bold: true, color: col, fontSize: 16, breakLine: true } }, { text: d, options: { color: C.background2, fontSize: 14, breakLine: true } }, { text: sc, options: { color: C.accent6, fontSize: 11 } }], { x: x + 0.2, y: 5.12, w: 2.25, h: 1.38, paraSpaceAfter: 3 });
    });
    s.addNotes('[1:35–2:15] Seguridad en dos capas. El login es la Hosted UI de Cognito con OAuth 2 y PKCE, así el frontend nunca ve contraseñas. Cognito entrega un JWT y una Lambda le agrega los scopes según el grupo: solicitantes, aprobadores o administradores. API Gateway valida la firma y el scope de cada ruta, y cada microservicio lo vuelve a validar con Spring Security. En la captura se ve: el solicitante recibe 403 al pedir Kafka, el administrador 200, y sin token o con un token alterado, 401.');

    // ===== 5. RabbitMQ =====
    s = nueva('MENSAJERÍA PUNTO A PUNTO', 'RabbitMQ: clúster de 2 nodos con DLQ', 'Plataforma');
    captura(s, 'term-rabbitmq.png', 0.6, 1.7, 7.3, 5.05, { alinear: 'izq', alt: 'Clúster RabbitMQ: exchanges, colas y bindings' });
    await filas(s, [
        ['FaServer', '2 nodos, un clúster', 'Misma Erlang cookie; colas quorum replicadas en ambos nodos.', C.accent3],
        ['FaRandom', 'Exchange topic', 'talleres360.eventos → notificaciones y auditoría por routing key.', C.accent3],
        ['FaFileInvoice', 'Exchange direct', 'talleres360.documentos → cola de comprobantes.', C.accent3],
        ['FaExclamationTriangle', '3 colas + DLQ', 'talleres360.dlx (direct) recibe lo que falla en cada cola.', C.accent5],
    ], 8.3, 1.75, 4.45, 1.25, { d: 0.56 });
    s.addNotes('[2:15–2:45] RabbitMQ se mantiene de la prueba anterior, también con docker-compose en una EC2: dos nodos en clúster con colas quorum. Hay un exchange topic para notificaciones y auditoría, un exchange direct para los comprobantes y un exchange direct de dead letter, con una DLQ por cada una de las tres colas de negocio. La captura es del clúster corriendo en AWS.');

    // ===== 6. Clúster Kafka =====
    pres.addSection({ title: 'Kafka' });
    s = nueva('KAFKA · CLÚSTER', 'Clúster Kafka: 3 Zookeeper + 3 brokers', 'Kafka');
    const stats = [['3', 'Zookeeper', 'quórum con 2 vivos'], ['3', 'brokers', 'Kafka 3.7 (Confluent 7.7.1)'], ['2', 'min.insync.replicas', 'réplicas que confirman'], ['all', 'acks del productor', 'idempotente, 10 reintentos']];
    stats.forEach(([n, t, d], i) => {
        const x = 0.6 + i * 3.1;
        tarjeta(s, x, 1.7, 2.85, 1.55, 'dato ' + t);
        texto(s, n, { x: x + 0.25, y: 1.78, w: 1.3, h: 0.9, fontSize: 48, bold: true, color: C.accent1, valign: 'middle' });
        texto(s, [{ text: t, options: { bold: true, fontSize: 14, breakLine: true } }, { text: d, options: { fontSize: 12, color: C.background2 } }], { x: x + 0.25, y: 2.62, w: 2.45, h: 0.6 });
    });
    captura(s, 'kui-brokers.png', 0.6, 3.5, 12.1, 3.2, { alt: 'Kafka UI: 3 brokers en línea' });
    s.addNotes('[2:45–3:20] El clúster Kafka corre con docker-compose en su propia EC2: tres Zookeeper y tres brokers. Zookeeper decide por mayoría, así que con tres nodos tolera que caiga uno. Los brokers tienen replicación 3 por defecto, min.insync.replicas 2, no permiten elegir líder a una réplica atrasada y no crean tópicos solos. El productor usa acks all e idempotencia. En Kafka UI se ven los tres brokers en línea, el controlador y cero réplicas desincronizadas.');

    // ===== 7. 3 particiones x 3 réplicas =====
    s = nueva('KAFKA · DISEÑO DE TÓPICOS', '¿Por qué 3 particiones y 3 réplicas?', 'Kafka');
    const col = [
        ['FaColumns', '3 particiones = paralelismo', 'Una partición la lee un solo consumidor del grupo: con 3, analitica-ms procesa con 3 consumidores a la vez. La clave tallerId mantiene el orden de cada taller.', C.accent1],
        ['FaClone', '3 réplicas = tolerancia a fallos', 'Cada partición vive en los 3 brokers con líderes repartidos. Con acks=all y minISR 2, si cae un broker se sigue leyendo y escribiendo sin perder datos.', C.accent2],
    ];
    for (let i = 0; i < 2; i++) {
        const x = 0.6 + i * 6.15;
        tarjeta(s, x, 1.7, 5.95, 2.05, 'justificación ' + i);
        await circulo(s, col[i][0], x + 0.25, 1.9, 0.56, col[i][3]);
        texto(s, col[i][1], { x: x + 1.0, y: 1.93, w: 4.8, h: 0.5, fontSize: 18, bold: true, valign: 'middle' });
        texto(s, col[i][2], { x: x + 0.25, y: 2.6, w: 5.45, h: 1.1, fontSize: 14, color: C.background2 });
    }
    captura(s, 'ppt/kui-t1.png', 0.6, 4.0, 8.0, 2.75, { alinear: 'izq', alt: 'Kafka UI: particiones de T1 con líderes distintos' });
    tarjeta(s, 8.9, 4.0, 3.8, 2.75, 'regla de durabilidad', C.accent1);
    texto(s, [{ text: 'La cuenta', options: { bold: true, fontSize: 16, breakLine: true } },
        { text: '1 broker caído → quedan 2 réplicas ≥ minISR 2 → se escribe.', options: { breakLine: true } },
        { text: '2 caídos → NotEnoughReplicas: el productor no escribe antes que arriesgar un mensaje.', options: {} }],
    { x: 9.15, y: 4.2, w: 3.35, h: 2.4, fontSize: 16, paraSpaceAfter: 8 });
    s.addNotes('[3:20–4:00] ¿Por qué tres y tres? Tres particiones me dan paralelismo: el grupo de analítica corre tres consumidores, uno por partición, y se puede escalar a tres instancias sin tocar nada; más particiones no aportan con este volumen. Como la clave es el id del taller, los eventos de un mismo taller siempre van a la misma partición y se procesan en orden. Tres réplicas me dan tolerancia a fallos: cada partición está en los tres brokers y cada una tiene un líder distinto. Con acks all y min ISR 2, si cae un broker siguen dos réplicas y se sigue escribiendo; si cayeran dos, Kafka prefiere rechazar la escritura antes que perder datos.');

    // ===== 8. Diseño de eventos =====
    s = nueva('KAFKA · DISEÑO DE EVENTOS', 'Dos tópicos, cuatro consumer groups', 'Kafka');
    captura(s, 'diagrama-flujo-eventos.png', 0.6, 1.7, 8.4, 5.0, { alinear: 'izq', alt: 'Flujo de eventos entre tópicos y consumer groups' });
    const topicos = [
        ['T1 · solicitudes.eventos', 'Historia de hechos · delete 7 días', 'SolicitudEventoDTO: tipo (creada, aprobada, rechazada, publicado), tallerId, cupos, solicitud', C.accent1],
        ['T2 · ocupacion.talleres', 'Estado actual · compact por taller', 'OcupacionTallerDTO: ocupación %, demanda %, nivel y nivel anterior', C.accent2],
    ];
    topicos.forEach(([t, p, d, colr], i) => {
        const y = 2.0 + i * 2.35;
        tarjeta(s, 9.3, y, 3.4, 2.15, 'tópico ' + t);
        texto(s, [{ text: t, options: { bold: true, color: colr, fontSize: 16, breakLine: true } }, { text: p, options: { bold: true, fontSize: 14, breakLine: true } }, { text: d, options: { fontSize: 14, color: C.background2 } }],
            { x: 9.5, y: y + 0.15, w: 3.05, h: 1.9, paraSpaceAfter: 4 });
    });
    s.addNotes('[4:00–4:40] El diseño de eventos: dos tópicos de negocio. T1 guarda los hechos de cada solicitud: taller publicado, solicitud creada, aprobada o rechazada. Es una historia, por eso se borra por antigüedad a los siete días. T2 guarda el estado de ocupación de cada taller; solo importa el último valor, por eso es compactado. Los mensajes son JSON con DTO versionados y un eventoId único. Hay cuatro consumer groups: analítica lee T1; catálogo y alertas leen T2 cada uno con su propio offset; y un monitor lee los Dead Letter Topics.');

    // ===== 9. Produce -> consume =====
    pres.addSection({ title: 'En vivo' });
    s = nueva('FLUJO EN VIVO', 'Produce → consume en tiempo real', 'En vivo');
    captura(s, 'ppt/analitica-top.png', 0.6, 1.7, 7.6, 5.05, { alinear: 'izq', alt: 'Tablero de analítica en vivo' });
    const flujo = [
        ['talleres-ms publica', 'Después del commit, con acks=all e idempotencia; si Kafka no responde, la solicitud igual se guarda.'],
        ['Clave = tallerId', 'El mismo taller siempre cae en la misma partición: orden garantizado.'],
        ['analitica-ms consume', '3 consumidores, commit manual por registro e idempotencia por eventoId.'],
        ['Publica en T2', 'Solo si cambió el estado del taller; el tablero refresca cada 3 s.'],
    ];
    flujo.forEach(([t, d], i) => {
        const y = 1.75 + i * 1.25;
        numero(s, i + 1, 8.55, y, 0.46);
        texto(s, [{ text: t, options: { bold: true, fontSize: 15, breakLine: true } }, { text: d, options: { fontSize: 13, color: C.background2 } }], { x: 9.2, y: y - 0.02, w: 3.5, h: 1.15 });
    });
    s.addNotes('[4:40–5:15] Así fluye un evento. Cuando un alumno pide un cupo, talleres-ms guarda la solicitud y, después del commit, publica el evento en T1 con acks all. La clave es el id del taller. analitica-ms lo consume con tres consumidores, confirma el offset recién después de procesar e ignora duplicados por eventoId. Si cambia el nivel del taller, publica el nuevo estado en T2. En el tablero se ven las métricas, el reparto por partición y la latencia del stream.');

    // ===== 10. Reacción en tiempo real =====
    s = nueva('FLUJO EN VIVO', 'El sistema reacciona solo', 'En vivo');
    captura(s, 'ppt/catalogo.png', 0.6, 1.7, 6.3, 3.5, { alinear: 'izq', alt: 'Catálogo con insignias de demanda' });
    captura(s, 'ppt/analitica-stream.png', 7.25, 1.7, 5.45, 5.05, { alinear: 'der', alt: 'Stream de eventos y alertas de ocupación' });
    const cadena = [['Solicitud', 1.15], ['T1', 0.7], ['≥ 80 %', 1.0], ['T2', 0.7], ['Insignia + alerta', 1.95]];
    let cx = 0.6;
    cadena.forEach(([c, w], i) => {
        s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: cx, y: 5.55, w, h: 0.7, rectRadius: 0.1, fill: { color: i === 4 ? C.accent1 : C.text2 }, line: { type: 'none' }, objectName: 'cadena ' + c });
        texto(s, c, { x: cx, y: 5.55, w, h: 0.7, fontSize: 14, bold: true, align: 'center', valign: 'middle' });
        if (i < 4) texto(s, '›', { x: cx + w, y: 5.55, w: 0.2, h: 0.7, fontSize: 20, bold: true, color: C.accent1, align: 'center', valign: 'middle' });
        cx += w + 0.2;
    });
    leyenda(s, 'El catálogo y las alertas leen T2 con consumer groups distintos.', 0.6, 6.4, 6.3);
    s.addNotes('[5:15–5:50] Y el sistema reacciona solo. Cuando la demanda de un taller cruza el 80 %, analitica-ms publica el nivel ALTA en T2. Ese mismo mensaje lo leen dos grupos distintos: talleres-ms pone la insignia en el catálogo que ve el alumno, y notificaciones-ms crea la alerta para los aprobadores. A la derecha se ve el stream de eventos con partición, offset y latencia, y las alertas que se generaron.');

    // ===== 11. Kafka UI =====
    pres.addSection({ title: 'Operación' });
    s = nueva('MONITOREO VISUAL', 'Kafka UI: tópicos y consumer groups', 'Operación');
    captura(s, 'ppt/kui-topicos.png', 0.6, 1.7, 6.6, 2.25, { alinear: 'izq', alt: 'Kafka UI: tópicos' });
    captura(s, 'ppt/kui-grupo.png', 0.6, 4.1, 6.6, 2.8, { alinear: 'izq', alt: 'Kafka UI: grupo talleres360-analitica' });
    await filas(s, [
        ['FaListUl', '4 tópicos 3 × 3', 'T1, T2 y sus dos DLT, sin réplicas desincronizadas.', C.accent2],
        ['FaUsers', 'Grupo analítica', '3 consumidores, uno por partición, lag 0.', C.accent2],
        ['FaEnvelopeOpenText', 'Mensajes', 'Partición, offset, clave y JSON de cada evento.', C.accent2],
        ['FaLock', 'Protegido', 'Login de formulario; el puerto 8090 solo abre al rango del administrador.', C.accent2],
    ], 7.75, 1.75, 4.95, 1.25, { d: 0.56 });
    s.addNotes('[5:50–6:20] Kafka UI también va en docker-compose. Aquí se ven los cuatro tópicos, todos con tres particiones y factor de replicación tres, y el grupo de analítica con sus tres consumidores, cada uno con su partición, offset y lag. Está protegido con usuario y contraseña, y el puerto solo se abre para la IP del administrador.');

    // ===== 12. Administración =====
    s = nueva('ADMINISTRACIÓN', 'kafka-admin-ms: Kafka administrado por API', 'Operación');
    captura(s, 'ppt/front-kafka.png', 0.6, 1.7, 5.3, 5.05, { alinear: 'izq', alt: 'Panel Kafka del frontend' });
    const ops = [
        ['FaPlusSquare', 'Tópicos', 'Crear y borrar; los del sistema están protegidos (409).'],
        ['FaSlidersH', 'Configuración', 'Retención, limpieza… solo claves permitidas.'],
        ['FaExpandArrowsAlt', 'Particiones', 'Solo aumentar: reducir responde 400.'],
        ['FaUsersCog', 'Consumer groups', 'Miembros, offsets y lag por partición.'],
        ['FaUndo', 'Reset de offsets', 'EARLIEST, LATEST o fecha; solo con el grupo vacío.'],
        ['FaSync', 'Sincronizar', 'Aplica la política declarada; idempotente.'],
    ];
    for (let i = 0; i < ops.length; i++) {
        const x = 6.3 + (i % 2) * 3.25, y = 1.7 + Math.floor(i / 2) * 1.62;
        tarjeta(s, x, y, 3.1, 1.45, 'operación ' + ops[i][1]);
        await circulo(s, ops[i][0], x + 0.18, y + 0.2, 0.46, C.accent4);
        texto(s, ops[i][1], { x: x + 0.78, y: y + 0.2, w: 2.2, h: 0.46, fontSize: 15, bold: true, valign: 'middle' });
        texto(s, ops[i][2], { x: x + 0.18, y: y + 0.75, w: 2.8, h: 0.65, fontSize: 12, color: C.background2 });
    }
    leyenda(s, 'Todas las rutas exigen el scope streaming/admin (API Gateway + @PreAuthorize).', 6.3, 6.6, 6.4);
    s.addNotes('[6:20–7:00] Para administrar Kafka hice un microservicio propio, kafka-admin-ms, que usa el AdminClient. Por API REST crea y borra tópicos, cambia su configuración, aumenta particiones, muestra consumer groups con su lag y resetea offsets. Tiene reglas para no romper nada: no deja borrar los tópicos del sistema, ni reducir particiones, ni tocar claves peligrosas, ni mover los offsets de un grupo que está consumiendo. Solo los administradores, con el scope streaming/admin, pueden usarlo. El frontend tiene un panel Kafka sobre esta API.');

    // ===== 13. Monitoreo =====
    s = nueva('MONITOREO', 'Offsets y lag: el pulso del consumidor', 'Operación');
    tarjeta(s, 0.6, 1.7, 7.4, 1.25, 'fórmula del lag');
    texto(s, [{ text: 'lag', options: { bold: true, color: C.accent1 } }, { text: '  =  offset final  −  offset confirmado', options: { bold: true } }], { x: 0.9, y: 1.7, w: 7.0, h: 0.75, fontSize: 26, valign: 'middle' });
    texto(s, 'Mensajes de la partición que el grupo todavía no procesa.', { x: 0.9, y: 2.4, w: 7.0, h: 0.4, fontSize: 14, color: C.background2 });
    captura(s, 'ppt/front-grupo.png', 0.6, 3.2, 7.4, 3.55, { alinear: 'izq', alt: 'Detalle del grupo analítica con lag por partición' });
    const filasT = [['Qué mirar', 'Sano'], ['Lag por partición', '0 o bajando'], ['Particiones sub-replicadas', '0'], ['Líderes por broker', 'repartidos'], ['Mensajes en el DLT', '0'], ['Estado del grupo', 'STABLE']];
    s.addTable(filasT.map((f, i) => f.map((c) => ({ text: c, options: { bold: i === 0, color: i === 0 ? C.text1 : C.background1, fill: { color: i === 0 ? C.accent2 : (i % 2 ? C.text2 : C.text1) } } }))),
        { x: 8.4, y: 1.7, w: 4.3, colW: [2.7, 1.6], rowH: 0.5, fontSize: 14, valign: 'middle', border: { type: 'solid', pt: 0.5, color: HEX.dk2 }, margin: 0.08 });
    texto(s, 'Si el lag crece: escalar consumidores (hasta 3) o revisar el DLT y los logs [KAFKA-ERROR].', { x: 8.4, y: 5.0, w: 4.3, h: 1.0, fontSize: 14, color: C.accent3 });
    s.addNotes('[7:00–7:40] El indicador clave es el lag: la diferencia entre el último offset de la partición y el último que confirmó el grupo. Si el lag está en cero o bajando, el consumidor da abasto; si crece, hay que escalar consumidores, hasta tres por las tres particiones, o revisar errores. Además miro particiones sub-replicadas, que los líderes estén repartidos, que el DLT esté vacío y que el grupo esté STABLE. Todo esto se ve en el panel, en Kafka UI o con kafka-consumer-groups.');

    // ===== 14. Tolerancia a fallos =====
    s = nueva('DEMO EN AWS', 'Tolerancia a fallos: se cae un broker', 'Operación');
    captura(s, 'term-caida-broker.png', 0.6, 1.7, 5.8, 5.05, { alinear: 'izq', alt: 'Demostración de la caída del broker 2' });
    const lineaT = [
        ['docker stop kafka-2', 'El ISR baja de 3 a 2 y los líderes del broker 2 pasan a otro en segundos.', C.accent5],
        ['El productor sigue escribiendo', 'acks=all se cumple con 2 réplicas en sincronía.', C.accent3],
        ['El negocio no se entera', 'Publicar, solicitar y aprobar por API Gateway: analitica-ms consume en 94–483 ms.', C.accent3],
        ['Grupos STABLE, lag 0', 'Ningún consumidor se detuvo.', C.accent2],
        ['kafka-2 vuelve', 'ISR completo en 10 s; elección de líder preferido y carga repartida otra vez.', C.accent2],
    ];
    lineaT.forEach(([t, d, colr], i) => {
        const y = 1.75 + i * 1.0;
        numero(s, i + 1, 6.8, y, 0.46, colr);
        texto(s, [{ text: t, options: { bold: true, fontSize: 15, breakLine: true } }, { text: d, options: { fontSize: 13, color: C.background2 } }], { x: 7.45, y: y - 0.02, w: 5.25, h: 0.95 });
    });
    s.addNotes('[7:40–8:25] La prueba de fuego: con el sistema en uso detuve el broker 2 en la EC2. El ISR de cada partición bajó de tres a dos y los líderes que tenía el broker 2 se movieron solos en segundos. El productor siguió escribiendo con acks all porque quedan dos réplicas. Por la API hice el flujo completo, publicar, solicitar y aprobar, y la analítica consumió los eventos. Los grupos siguieron estables y sin lag. Al levantar el broker 2 se puso al día en diez segundos y con una elección de líder preferido volvió a quedar todo repartido.');

    // ===== 15. Configuración y errores =====
    pres.addSection({ title: 'Cierre' });
    s = nueva('CASOS DE USO Y CONFIGURACIÓN', 'Cada tópico configurado para su uso', 'Cierre');
    const cab = ['Tópico', 'Part. × répl.', 'Limpieza y retención', 'Para qué'];
    const datosT = [
        ['T1 solicitudes.eventos', '3 × 3', 'delete · 7 días · 1 GiB · lz4', 'Historia reprocesable (reset a EARLIEST)'],
        ['T2 ocupacion.talleres', '3 × 3', 'compact · último valor por taller', 'Un consumidor nuevo reconstruye el estado'],
        ['*.DLT (2 tópicos)', '3 × 3', 'delete · 14 días', 'Tiempo para revisar y reprocesar fallas'],
    ];
    s.addTable([cab, ...datosT].map((f, i) => f.map((c, j) => ({ text: c, options: { bold: i === 0 || j === 0, color: i === 0 ? C.text1 : C.background1, fill: { color: i === 0 ? C.accent1 : (i % 2 ? C.text2 : C.text1) } } }))),
        { x: 0.6, y: 1.7, w: 12.1, colW: [3.0, 1.6, 3.6, 3.9], rowH: 0.55, fontSize: 14, valign: 'middle', border: { type: 'solid', pt: 0.5, color: HEX.dk2 }, margin: 0.08 });
    texto(s, 'Todos con min.insync.replicas = 2 · tópicos creados a propósito (auto.create desactivado)', { x: 0.6, y: 4.0, w: 12.1, h: 0.35, fontSize: 13, italic: true, color: C.accent6 });
    const err = [
        ['FaBan', 'Error permanente', 'JSON ilegible o evento inválido: va al DLT al primer intento, sin trabar la partición.', C.accent5],
        ['FaRedo', 'Error transitorio', 'BD caída o timeout: 3 reintentos (esperas de 1, 2 y 4 s); si fallan, al DLT.', C.accent3],
        ['FaCheckDouble', 'Sin duplicados', 'Commit manual por registro + idempotencia por eventoId: at-least-once seguro.', C.accent2],
    ];
    for (let i = 0; i < err.length; i++) {
        const x = 0.6 + i * 4.1;
        tarjeta(s, x, 4.6, 3.9, 1.85, 'error ' + err[i][1]);
        await circulo(s, err[i][0], x + 0.22, 4.8, 0.5, err[i][3]);
        texto(s, err[i][1], { x: x + 0.85, y: 4.8, w: 2.9, h: 0.5, fontSize: 16, bold: true, valign: 'middle' });
        texto(s, err[i][2], { x: x + 0.22, y: 5.45, w: 3.5, h: 0.9, fontSize: 14, color: C.background2 });
    }
    s.addNotes('[8:25–9:00] Cada tópico tiene la configuración de su caso de uso: T1 borra a los siete días porque es una historia que quiero poder reprocesar; T2 es compactado porque solo importa el último estado de cada taller; y los DLT guardan catorce días para tener tiempo de revisar. Los errores se separan: un mensaje que no es JSON o un evento inválido va directo al DLT, sin reintentar, para no trabar la partición; un error transitorio se reintenta tres veces con espera creciente. Y con commit manual más idempotencia, nada se procesa dos veces.');

    // ===== 16. Cierre =====
    s = pres.addSlide({ masterName: 'PORTADA', sectionTitle: 'Cierre' });
    s.addText('CONCLUSIÓN', { placeholder: 'kicker' });
    s.addText('Kafka suma, no reemplaza', { placeholder: 'title' });
    s.addText('Reacción en tiempo real sin romper el flujo REST ni RabbitMQ', { placeholder: 'body' });
    const cierre = [
        ['FaBolt', 'Tiempo real', 'Analítica, insignias y alertas a partir de un mismo evento.'],
        ['FaShieldAlt', 'Durable y seguro', 'Sobrevive a la caída de un broker; JWT con scopes en dos capas.'],
        ['FaTools', 'Operable', 'Kafka UI, kafka-admin-ms y lag a la vista; 75 pruebas en CI.'],
    ];
    for (let i = 0; i < cierre.length; i++) {
        const x = 0.8 + i * 4.0;
        await circulo(s, cierre[i][0], x, 4.05, 0.62, [C.accent1, C.accent2, C.accent4][i]);
        texto(s, [{ text: cierre[i][1], options: { bold: true, fontSize: 18, breakLine: true } }, { text: cierre[i][2], options: { fontSize: 14, color: C.background2 } }], { x, y: 4.8, w: 3.6, h: 1.1 });
    }
    texto(s, [{ text: 'Próximos pasos: ', options: { bold: true, color: C.accent3 } }, { text: 'KRaft en vez de Zookeeper · brokers en zonas distintas · Schema Registry · alarmas de lag en CloudWatch' }],
        { x: 0.8, y: 6.05, w: 11.8, h: 0.45, fontSize: 14, color: C.background2 });
    texto(s, '¿Preguntas?', { x: 0.8, y: 6.6, w: 6, h: 0.5, fontSize: 20, bold: true, color: C.accent1 });
    s.addNotes('[9:00–9:20] Para cerrar: Kafka le dio a Talleres360 lo que faltaba, reacción en tiempo real a partir de un mismo evento, sin romper el flujo REST ni RabbitMQ. Es durable, porque sobrevive a la caída de un broker; es seguro, con JWT y scopes revisados en el gateway y en cada servicio; y es operable, con Kafka UI, un microservicio administrador y 75 pruebas automáticas. Como mejora, pasaría a KRaft y repartiría los brokers en zonas distintas. Muchas gracias, ¿preguntas?');

    await pres.writeFile({ fileName: SALIDA });
    if (APPLY_THEME) { const { applyTheme } = require(APPLY_THEME); await applyTheme(SALIDA, THEME); }
    console.log('escrito', SALIDA);
})().catch((e) => { console.error(e); process.exit(1); });
