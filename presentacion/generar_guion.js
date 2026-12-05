// Genera presentacion/GUION_EP6_Heinrich_Gromsch.docx: tiempos, texto por lámina (las mismas notas del orador del .pptx),
// mapa de la rúbrica, preguntas probables y lista de chequeo.
// Uso: NODE_PATH=<node_modules con docx> node presentacion/generar_guion.js
const fs = require('fs');
const path = require('path');
const { Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell, HeadingLevel, AlignmentType, WidthType,
    ShadingType, BorderStyle, LevelFormat, Footer, PageNumber } = require('docx');

const AZUL = '1C2340', NARANJO = 'E8562A', GRIS = '5B6275';

// Las notas del orador se leen del generador de la presentación, para que guion y láminas digan lo mismo.
const fuente = fs.readFileSync(path.join(__dirname, 'generar_presentacion.js'), 'utf8');
const notas = [...fuente.matchAll(/s\.addNotes\('((?:[^'\\]|\\.)*)'\)/g)].map((m) => m[1].replace(/\\'/g, "'"));
const nombres = ['Portada', 'Saber la demanda de cada taller en tiempo real', 'Arquitectura desplegada en AWS', 'Cognito + API Gateway + JWT con scopes',
    'RabbitMQ: clúster de 2 nodos con DLQ', 'Clúster Kafka: 3 Zookeeper + 3 brokers', '¿Por qué 3 particiones y 3 réplicas?', 'Dos tópicos, cuatro consumer groups',
    'Produce → consume en tiempo real', 'El sistema reacciona solo', 'Kafka UI: tópicos y consumer groups', 'kafka-admin-ms: Kafka administrado por API',
    'Offsets y lag: el pulso del consumidor', 'Tolerancia a fallos: se cae un broker', 'Cada tópico configurado para su uso', 'Cierre: Kafka suma, no reemplaza'];
const mensajes = ['Quién soy y qué presento: Kafka agregado a Talleres360, desplegado en AWS.',
    'Kafka resuelve la demanda en tiempo real; RabbitMQ sigue con las tareas puntuales.',
    'Todo en AWS con Terraform; en naranjo, lo nuevo de esta entrega.',
    'Cognito (OAuth2 + PKCE) emite el JWT; API Gateway y Spring validan el scope.',
    'RabbitMQ: 2 nodos, exchanges topic y direct, 3 colas con su DLQ.',
    '3 Zookeeper (quórum) + 3 brokers; replicación 3, minISR 2, acks=all.',
    '3 particiones = paralelismo y orden por taller; 3 réplicas = sobrevive a un broker caído.',
    'T1 guarda la historia (delete), T2 el estado actual (compact); 4 consumer groups.',
    'Publicar tras el commit, clave tallerId, commit manual e idempotencia.',
    'Demanda ≥ 80 % → T2 → insignia en el catálogo y alerta a aprobadores.',
    'Kafka UI muestra tópicos 3 × 3, mensajes y grupos con lag 0.',
    'kafka-admin-ms administra Kafka por API, con reglas que evitan operaciones peligrosas.',
    'lag = offset final − offset confirmado; sano si está en 0 o bajando.',
    'Se cayó kafka-2 y nada se detuvo; volvió al ISR en 10 s.',
    'Cada tópico con la retención y limpieza de su uso; errores permanentes al DLT, transitorios se reintentan.',
    'Kafka suma, no reemplaza: tiempo real, durable, seguro y operable.'];
if (mensajes.length !== nombres.length) throw new Error('faltan mensajes');
if (notas.length !== nombres.length) throw new Error(`se esperaban ${nombres.length} notas y hay ${notas.length}`);

function runs(t, base = {}) {
    const out = []; const re = /(\*\*[^*]+\*\*|`[^`]+`)/g; let u = 0, m;
    while ((m = re.exec(t))) {
        if (m.index > u) out.push(new TextRun({ text: t.slice(u, m.index), ...base }));
        out.push(m[0].startsWith('**') ? new TextRun({ text: m[0].slice(2, -2), bold: true, ...base }) : new TextRun({ text: m[0].slice(1, -1), font: 'Consolas', size: 19, ...base }));
        u = m.index + m[0].length;
    }
    if (u < t.length) out.push(new TextRun({ text: t.slice(u), ...base }));
    return out;
}
const P = (t, o = {}) => new Paragraph({ children: runs(t), spacing: { after: 120, line: 288 }, ...o });
const H1 = (t, salto = false) => new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun(t)], pageBreakBefore: salto });
const H2 = (t) => new Paragraph({ heading: HeadingLevel.HEADING_2, children: [new TextRun(t)] });
const B = (t) => new Paragraph({ numbering: { reference: 'v', level: 0 }, children: runs(t), spacing: { after: 60, line: 276 } });
const CHK = (t) => new Paragraph({ numbering: { reference: 'c', level: 0 }, children: runs(t), spacing: { after: 60, line: 276 } });

const borde = { style: BorderStyle.SINGLE, size: 4, color: 'D5D9E5' };
function tabla(cab, filas, anchos) {
    const celda = (t, i, c) => new TableCell({
        width: { size: anchos[i], type: WidthType.DXA }, borders: { top: borde, bottom: borde, left: borde, right: borde },
        shading: c ? { type: ShadingType.CLEAR, fill: AZUL, color: 'auto' } : undefined, margins: { top: 60, bottom: 60, left: 100, right: 100 },
        children: String(t).split('\n').map((l) => new Paragraph({ children: runs(l, c ? { bold: true, color: 'FFFFFF', size: 19 } : { size: 19 }), spacing: { after: 0, line: 252 } })),
    });
    return new Table({ width: { size: anchos.reduce((a, b) => a + b, 0), type: WidthType.DXA }, columnWidths: anchos,
        rows: [new TableRow({ tableHeader: true, children: cab.map((c, i) => celda(c, i, true)) }), ...filas.map((f) => new TableRow({ children: f.map((c, i) => celda(c, i, false)) }))] });
}

// tiempos tomados de las notas: [m:ss–m:ss]
const tramos = notas.map((n) => { const m = n.match(/^\[(\d+:\d\d)–(\d+:\d\d)\]\s*/); return { ini: m[1], fin: m[2], texto: n.slice(m[0].length) }; });
const seg = (t) => { const [a, b] = t.split(':').map(Number); return a * 60 + b; };

const c = [];
c.push(new Paragraph({ children: [new TextRun({ text: 'DSY1107 · EP6 · GUION DEL RELATOR', bold: true, color: NARANJO, size: 20 })], spacing: { after: 80 } }));
c.push(new Paragraph({ children: [new TextRun({ text: 'Talleres360 + Apache Kafka', bold: true, size: 44, color: AZUL })], spacing: { after: 60 } }));
c.push(P(`Presentación individual de 5 a 10 minutos · **16 láminas · ${Math.floor(seg(tramos.at(-1).fin) / 60)} min ${seg(tramos.at(-1).fin) % 60} s de guion** (40 s de holgura bajo el máximo) · Heinrich Werner Gromsch Sanz`));
c.push(P('El texto de cada lámina es el mismo de las notas del orador del PowerPoint (Vista del moderador). No hay que leerlo: es la idea a decir con tus palabras. Las cifras que se citan son las medidas en AWS y están en las capturas.'));

c.push(H1('1. Tiempos'));
c.push(tabla(['#', 'Lámina', 'Tramo', 'Dura', 'Mensaje en una frase'], tramos.map((t, i) => [String(i + 1), nombres[i], `${t.ini}–${t.fin}`, `${seg(t.fin) - seg(t.ini)} s`,
    mensajes[i]]), [400, 2700, 1100, 700, 4460]));
c.push(P(''));
c.push(P('**Si vas justo de tiempo:** acorta la 5 (RabbitMQ) y la 11 (Kafka UI) a una frase cada una; **nunca recortes** la 7 (justificación 3 × 3), la 13 (lag) ni la 14 (caída del broker): juntas valen 40 % de la rúbrica.'));

c.push(H1('2. Mapa de la rúbrica', true));
c.push(tabla(['Criterio de la pauta', 'Peso', 'Láminas', 'Qué decir para cumplirlo'], [
    ['3 Zookeeper + 3 brokers y tolerancia a fallos', '10 %', '6, 14', 'Quórum de Zookeeper (2 de 3); caída real de kafka-2 con ISR 3 → 2 y recuperación en 10 s'],
    ['Justificación de 3 particiones y 3 réplicas', '10 %', '7', 'Paralelismo (3 consumidores) y orden por clave; durabilidad con acks=all + minISR 2'],
    ['Kafka UI', '5 %', '6, 11', 'Brokers, tópicos 3 × 3, mensajes con offset y clave, grupos con lag'],
    ['Flujo de producción y consumo', '12 %', '8, 9', 'Productor después del commit, clave tallerId, commit manual, idempotencia'],
    ['Diseño de eventos', '6 %', '8', 'T1 historia (delete) y T2 estado (compact); DTO versionados con eventoId'],
    ['Reacción en tiempo real', '12 %', '9, 10', 'Demanda ≥ 80 % → T2 → insignia en el catálogo + alerta a aprobadores'],
    ['Conceptos de administración', '15 %', '12', 'AdminClient: tópicos, configuración, particiones, grupos, reset de offsets y reglas de seguridad'],
    ['Monitoreo de offsets y lag', '15 %', '13 (y 11)', 'Fórmula del lag, qué valores son sanos y qué hacer si crece'],
    ['Casos de uso y configuración', '15 %', '2, 15', '4 casos de uso; retención, limpieza y minISR de cada tópico; manejo de errores'],
    ['Requisitos de la plataforma (API Manager, JWT, Cognito, OAuth2/OIDC, nube, RabbitMQ 2 nodos + DLQ, exchanges direct y topic)', '—', '3, 4, 5', 'Mostrarlo rápido: ya estaba en la Prueba 2, pero la pauta pide que se vea'],
], [3000, 700, 1100, 4560]));

c.push(H1('3. Texto por lámina', true));
tramos.forEach((t, i) => {
    c.push(H2(`${i + 1}. ${nombres[i]}  ·  ${t.ini}–${t.fin}`));
    c.push(P(t.texto));
});

c.push(H1('4. Preguntas probables', true));
const preguntas = [
    ['¿Por qué Zookeeper y no KRaft?', 'La pauta pide 3 Zookeeper + 3 brokers. KRaft (Kafka sin Zookeeper) es el modo por defecto desde Kafka 4 y es la primera mejora que propongo; el diseño de tópicos y consumidores no cambia.'],
    ['¿Qué pasa si caen dos brokers?', 'Queda 1 réplica en sincronía, menos que min.insync.replicas = 2: un productor con acks=all recibe NotEnoughReplicas y no escribe. Se prefiere no escribir antes que perder datos. Las lecturas siguen desde el líder que queda. Además, con 2 Zookeeper caídos se pierde el quórum.'],
    ['¿Y si cae la EC2 completa?', 'Se cae el clúster: los 3 brokers comparten máquina por el límite de AWS Academy. Es la segunda mejora: brokers en EC2 y zonas de disponibilidad distintas, o Amazon MSK. Aun así, talleres-ms guarda la solicitud aunque Kafka no responda (max.block.ms = 5 s).'],
    ['¿Por qué no 6 o 12 particiones?', 'Con este volumen 3 consumidores sobran; más particiones suman archivos abiertos, rebalanceos más largos y más tiempo de elección de líderes. Se pueden aumentar después con kafka-admin-ms (nunca reducir), con el costo de que las claves cambian de partición.'],
    ['¿Cómo garantizas el orden?', 'La clave es el tallerId: todos los eventos de un taller van a la misma partición, que se lee en orden. La idempotencia del productor permite hasta 5 envíos en vuelo sin desordenar.'],
    ['¿Es exactly-once?', 'Es at-least-once con efecto exactamente una vez: el offset se confirma después de procesar y cada servicio descarta los eventoId que ya procesó. Los consumidores usan read_committed.'],
    ['¿Diferencia entre delete y compact?', 'delete borra segmentos por antigüedad o tamaño (T1 guarda 7 días de historia). compact conserva el último mensaje de cada clave (T2 guarda el estado actual de cada taller y permite reconstruirlo desde cero).'],
    ['¿Qué es el lag y qué haces si sube?', 'Offset final de la partición menos el offset confirmado del grupo. Si crece: escalar consumidores (hasta 3, uno por partición), revisar logs [KAFKA-ERROR] y el DLT, o ver si la base de datos está lenta.'],
    ['¿Qué pasa con un mensaje malo?', 'Si no es JSON o el evento no pasa la validación, va al Dead Letter Topic al primer intento, en la misma partición y con cabeceras de la excepción y del offset original; el consumidor sigue con el siguiente. Los errores transitorios se reintentan 3 veces (1, 2 y 4 s) antes del DLT.'],
    ['¿Cómo reprocesas la historia?', 'Detengo analitica-ms, reseteo el offset del grupo a EARLIEST con kafka-admin-ms (rechaza el reset si el grupo tiene consumidores activos: 409) y lo vuelvo a iniciar.'],
    ['¿Para qué kafka-admin-ms si existe Kafka UI?', 'Kafka UI es para mirar; kafka-admin-ms es una API automatizable, protegida con el scope streaming/admin de Cognito e integrada al front, y aplica reglas que Kafka UI no tiene: tópicos del sistema protegidos, solo claves de configuración permitidas, reset solo con el grupo vacío.'],
    ['¿Por qué mantener RabbitMQ?', 'Para tareas puntuales con un solo consumidor (notificar, comprobante, auditoría) RabbitMQ es más simple: enrutamiento por exchanges, DLQ por cola. Kafka se usa donde aporta: varios lectores del mismo evento, orden y retención.'],
    ['¿Cómo se valida el JWT?', 'API Gateway usa un JWT authorizer con las llaves públicas (JWKS) de Cognito: firma, emisor, audiencia y expiración, y un scope por ruta. Cada microservicio lo vuelve a validar como resource server de Spring Security con @PreAuthorize.'],
    ['¿Qué es cooperative-sticky?', 'Una estrategia de asignación de particiones: en un rebalanceo solo se mueven las particiones necesarias y el resto de los consumidores sigue procesando, en vez de detener a todo el grupo.'],
    ['¿Cómo se despliega?', 'Terraform crea todo en AWS Academy; la EC2 de Kafka levanta docker compose desde su user_data (3 Zookeeper, 3 brokers, kafka-init que crea los tópicos y Kafka UI). Los microservicios van en ECS Fargate con imágenes en ECR.'],
];
preguntas.forEach(([q, r]) => { c.push(new Paragraph({ children: [new TextRun({ text: q, bold: true, color: AZUL })], spacing: { before: 160, after: 40 }, keepNext: true })); c.push(P(r)); });

c.push(H1('5. Antes de presentar', true));
[
    'Abrir el .pptx en **Vista del moderador** para ver las notas y el cronómetro.',
    'Ensayar con cronómetro al menos una vez: la meta es 9:20, con margen hasta 10:00.',
    'Si quieres mostrar algo en vivo, el laboratorio de AWS Academy debe estar encendido (la sesión dura 4 horas) y las tareas ECS y las EC2 arriba. Sin laboratorio, las capturas de las láminas son la evidencia: todas son del despliegue real.',
    'Demo en vivo opcional (1 minuto, reemplaza parte de la lámina 10): entrar al front como alumno, solicitar un cupo en un taller casi lleno y mostrar en «Analítica en vivo» el evento nuevo con su partición y offset, y la alerta.',
    'Tener a mano la URL del repositorio: github.com/hgromsch/DSY1107-Prueba3.',
    'Si te preguntan por algo que no está en las láminas, el informe EP5 tiene el detalle (secciones 3 a 8).',
].forEach((t) => c.push(CHK(t)));

const doc = new Document({
    creator: 'Heinrich Werner Gromsch Sanz', title: 'Guion EP6 — Talleres360 + Apache Kafka',
    styles: {
        default: { document: { run: { font: 'Arial', size: 21, color: '23283A' } } },
        paragraphStyles: [
            { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: 'Arial', size: 30, bold: true, color: AZUL }, paragraph: { spacing: { before: 240, after: 160 }, keepNext: true, outlineLevel: 0 } },
            { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: 'Arial', size: 23, bold: true, color: NARANJO }, paragraph: { spacing: { before: 220, after: 80 }, keepNext: true, outlineLevel: 1 } },
        ],
    },
    numbering: { config: [
        { reference: 'v', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 300 } } } }] },
        { reference: 'c', levels: [{ level: 0, format: LevelFormat.BULLET, text: '☐', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 320 } } } }] },
    ] },
    sections: [{
        properties: { page: { size: { width: 12240, height: 15840 }, margin: { top: 1300, bottom: 1300, left: 1440, right: 1440 } } },
        footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ children: ['Guion EP6 · ', PageNumber.CURRENT], size: 17, color: GRIS })] })] }) },
        children: c,
    }],
});
Packer.toBuffer(doc).then((b) => { const f = path.join(__dirname, 'GUION_EP6_Heinrich_Gromsch.docx'); fs.writeFileSync(f, b); console.log('escrito', f, tramos.length, 'láminas', seg(tramos.at(-1).fin), 's'); });
