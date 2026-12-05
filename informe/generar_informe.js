// Genera informe/INFORME_EP5_Heinrich_Gromsch.docx a partir de este guion y de las capturas de informe/img.
// Uso: NODE_PATH=<carpeta con node_modules/docx> node informe/generar_informe.js
const fs = require('fs');
const path = require('path');
const {
    Document, Packer, Paragraph, TextRun, ImageRun, Table, TableRow, TableCell, HeadingLevel,
    AlignmentType, WidthType, ShadingType, BorderStyle, LevelFormat, PageBreak, Footer, Header,
    PageNumber, ExternalHyperlink, TabStopType, Bookmark, InternalHyperlink,
} = require('docx');

const IMG = path.join(__dirname, 'img');
const SALIDA = path.join(__dirname, 'INFORME_EP5_Heinrich_Gromsch.docx');
const AZUL = '2A37A8';
const NARANJO = 'C2481F';
const GRIS = '5B6275';
const ANCHO_TEXTO = 9360; // carta con márgenes de 1,25" (12240 - 2*1440... ajustado abajo)

// ---------- utilidades de texto ----------
function runs(texto, base = {}) {
    // **negrita**, `código`, *cursiva*
    const partes = [];
    const re = /(\*\*[^*]+\*\*|`[^`]+`|\*[^*]+\*)/g;
    let ult = 0, m;
    while ((m = re.exec(texto))) {
        if (m.index > ult) partes.push(new TextRun({ text: texto.slice(ult, m.index), ...base }));
        const t = m[0];
        if (t.startsWith('**')) partes.push(new TextRun({ text: t.slice(2, -2), bold: true, ...base }));
        else if (t.startsWith('`')) partes.push(new TextRun({ text: t.slice(1, -1), font: 'Consolas', size: 19, color: AZUL, ...base }));
        else partes.push(new TextRun({ text: t.slice(1, -1), italics: true, ...base }));
        ult = m.index + t.length;
    }
    if (ult < texto.length) partes.push(new TextRun({ text: texto.slice(ult), ...base }));
    return partes;
}
const P = (t, o = {}) => new Paragraph({ children: runs(t), spacing: { after: 140, line: 288 }, alignment: AlignmentType.JUSTIFIED, ...o });
// Encabezados con marcador, para el índice con enlaces internos.
const indice = [];
function marcado(t, nivel) { const id = 'sec' + (indice.length + 1); indice.push({ t, nivel, id }); return [new Bookmark({ id, children: [new TextRun(t)] })]; }
const H1 = (t) => new Paragraph({ heading: HeadingLevel.HEADING_1, children: marcado(t, 1), pageBreakBefore: true });
const H1c = (t) => new Paragraph({ heading: HeadingLevel.HEADING_1, children: marcado(t, 1) });
const H2 = (t) => new Paragraph({ heading: HeadingLevel.HEADING_2, children: marcado(t, 2) });
const H3 = (t) => new Paragraph({ heading: HeadingLevel.HEADING_3, children: [new TextRun(t)] });
const B = (t, nivel = 0) => new Paragraph({ numbering: { reference: 'vinetas', level: nivel }, children: runs(t), spacing: { after: 60, line: 276 } });
const N = (t) => new Paragraph({ numbering: { reference: 'numeros', level: 0 }, children: runs(t), spacing: { after: 60, line: 276 } });
const NOTA = (t) => new Paragraph({
    children: runs(t, { size: 20, color: '3D4457' }), spacing: { before: 80, after: 160, line: 276 },
    shading: { type: ShadingType.CLEAR, fill: 'EEF0FB', color: 'auto' },
    border: { left: { style: BorderStyle.SINGLE, size: 18, color: AZUL, space: 8 } }, indent: { left: 160, right: 120 },
});
const CODIGO = (lineas) => lineas.map((l, i) => new Paragraph({
    children: [new TextRun({ text: l || ' ', font: 'Consolas', size: 17, color: '1D2333' })],
    shading: { type: ShadingType.CLEAR, fill: 'F3F4F8', color: 'auto' },
    spacing: { before: i === 0 ? 80 : 0, after: i === lineas.length - 1 ? 160 : 0, line: 240 }, indent: { left: 120, right: 120 },
}));

// ---------- tablas ----------
const borde = { style: BorderStyle.SINGLE, size: 4, color: 'D5D9E5' };
const bordes = { top: borde, bottom: borde, left: borde, right: borde };
function tabla(cabecera, filas, anchos) {
    const total = anchos.reduce((a, b) => a + b, 0);
    const celda = (t, i, esCab) => new TableCell({
        width: { size: anchos[i], type: WidthType.DXA }, borders: bordes,
        shading: esCab ? { type: ShadingType.CLEAR, fill: AZUL, color: 'auto' } : undefined,
        margins: { top: 60, bottom: 60, left: 100, right: 100 },
        children: String(t).split('\n').map((linea) => new Paragraph({
            children: runs(linea, esCab ? { bold: true, color: 'FFFFFF', size: 19 } : { size: 19 }), spacing: { after: 0, line: 252 },
        })),
    });
    return new Table({
        width: { size: total, type: WidthType.DXA }, columnWidths: anchos,
        rows: [new TableRow({ tableHeader: true, children: cabecera.map((c, i) => celda(c, i, true)) }),
            ...filas.map((f, j) => new TableRow({ children: f.map((c, i) => celda(c, i, false)) }))],
    });
}
const ESPACIO = () => new Paragraph({ children: [], spacing: { after: 80 } });

// ---------- figuras ----------
let nFig = 0;
function dimsPng(f) { const b = fs.readFileSync(f); return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) }; }
function FIG(archivo, leyenda, anchoPulg = 6.5, altoMax = 8.3) {
    const f = path.join(IMG, archivo); const { w, h } = dimsPng(f);
    let ancho = anchoPulg * 96; let alto = ancho * h / w;
    if (alto > altoMax * 96) { alto = altoMax * 96; ancho = alto * w / h; }
    nFig += 1;
    return [
        new Paragraph({ alignment: AlignmentType.CENTER, keepNext: true, spacing: { before: 120, after: 60 },
            children: [new ImageRun({ type: 'png', data: fs.readFileSync(f), transformation: { width: Math.round(ancho), height: Math.round(alto) },
                altText: { title: leyenda, description: leyenda, name: archivo } })] }),
        new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 220 },
            children: [new TextRun({ text: `Figura ${nFig}. `, bold: true, size: 18, color: GRIS }), ...runs(leyenda, { italics: true, size: 18, color: GRIS })] }),
    ];
}

// =====================================================================
const c = [];

// ---------- Portada ----------
c.push(new Paragraph({ spacing: { before: 1800 }, children: [new TextRun({ text: 'DSY1107 · DESARROLLO CLOUD NATIVE I', bold: true, color: NARANJO, size: 22 })] }));
c.push(new Paragraph({ spacing: { before: 200, after: 120 }, children: [new TextRun({ text: 'Talleres360 + Apache Kafka', bold: true, size: 60, color: '1D2333' })] }));
c.push(new Paragraph({ spacing: { after: 400 }, children: [new TextRun({ text: 'Informe técnico · Evaluación Parcial N°5 (encargo)', size: 30, color: AZUL })] }));
c.push(new Paragraph({ border: { bottom: { style: BorderStyle.SINGLE, size: 12, color: NARANJO, space: 4 } }, children: [] }));
c.push(new Paragraph({ spacing: { before: 300, after: 80 }, children: runs('Mensajería de eventos en tiempo real con Kafka (3 Zookeeper + 3 brokers), administración por API, Kafka UI, clúster RabbitMQ de 2 nodos y seguridad con Amazon Cognito, desplegado en AWS.', { size: 24, color: '3D4457' }) }));
c.push(new Paragraph({ spacing: { before: 900, after: 60 }, children: [new TextRun({ text: 'Estudiante: ', bold: true, size: 22 }), new TextRun({ text: 'Heinrich Werner Gromsch Sanz', size: 22 })] }));
c.push(new Paragraph({ spacing: { after: 60 }, children: [new TextRun({ text: 'Modalidad: ', bold: true, size: 22 }), new TextRun({ text: 'individual', size: 22 })] }));
c.push(new Paragraph({ spacing: { after: 60 }, children: [new TextRun({ text: 'Fecha: ', bold: true, size: 22 }), new TextRun({ text: 'diciembre de 2026', size: 22 })] }));
c.push(new Paragraph({ spacing: { after: 60 }, children: [new TextRun({ text: 'Repositorio: ', bold: true, size: 22 }),
    new ExternalHyperlink({ link: 'https://github.com/hgromsch/DSY1107-Prueba3', children: [new TextRun({ text: 'github.com/hgromsch/DSY1107-Prueba3', style: 'Hyperlink', size: 22 })] })] }));
c.push(new Paragraph({ children: [new PageBreak()] }));

// ---------- Índice ----------
c.push(new Paragraph({ children: [new TextRun({ text: 'Contenido', bold: true, size: 32, color: AZUL })], spacing: { after: 200 } }));
const POS_INDICE = c.length; // el índice se inserta aquí al final

// ---------- 1. Introducción ----------
c.push(H1('1. Introducción'));
c.push(P('**Talleres360** es el sistema de solicitud y aprobación de talleres construido en las evaluaciones anteriores: un usuario del grupo *solicitantes* pide un cupo, un *aprobador* lo acepta o rechaza y un *administrador* opera la plataforma. Corre en AWS con un frontend React (Amplify), Amazon Cognito como IDaaS, API Gateway como API Manager, microservicios Spring Boot en ECS Fargate, PostgreSQL en RDS y un clúster RabbitMQ de 2 nodos, todo declarado con Terraform.'));
c.push(P('Esta entrega incorpora **Apache Kafka** para un problema que la mensajería punto a punto no resuelve bien: **saber en tiempo real cuánta demanda tiene cada taller**. Cada cambio de una solicitud se publica como un *hecho* en un tópico; un microservicio nuevo (`analitica-ms`) lo consume, calcula ocupación y demanda, y cuando un taller cambia de nivel (baja → media → alta → agotado) publica su estado en un segundo tópico, del que se alimentan el catálogo (que muestra una insignia de demanda) y el servicio de notificaciones (que alerta a los aprobadores). Además se agrega `kafka-admin-ms`, que administra tópicos, configuraciones y consumer groups por API REST, y una consola en el frontend y en Kafka UI para monitorear offsets y lag.'));
c.push(P('El objetivo de diseño fue doble: que Kafka aporte algo que antes no existía (analítica en vivo, historia reprocesable, varios consumidores independientes del mismo evento) y **no romper lo existente**: el flujo REST y la mensajería RabbitMQ de la Prueba 2 siguen funcionando igual, y si Kafka no está disponible la solicitud igual se registra.'));
c.push(NOTA('**Nota sobre el frontend:** la pauta indica Angular, pero el docente pidió que el frontend fuera React; se mantiene React + Vite como en las pruebas anteriores. El trabajo es individual.'));
c.push(H2('1.1 Mapa de requisitos de la pauta'));
c.push(P('La tabla indica dónde está cada requisito del encargo en el código y en este informe.'));
c.push(tabla(['Requisito del encargo', 'Dónde está', 'Sección'], [
    ['Microservicios Spring Boot + frontend', '`backend/` (5 ms), `frontend/` (React)', '2'],
    ['Productores y consumidores Kafka con DTO en 2 tópicos', '`streaming/` de talleres-ms, analitica-ms y notificaciones-ms', '3.3 – 3.5'],
    ['Microservicio administrador de Kafka (tópicos, configuración, consumer groups)', '`backend/kafka-admin-ms` + pestaña «Kafka» del front', '4'],
    ['Manejo de errores: logging, validación y reintentos', '`KafkaErrorConfig`, `ValidadorEventos`, `ContextoLog`, DLT', '3.6'],
    ['Parámetros de los tópicos: retención, limpieza, particiones, réplicas', '`kafka/scripts/topicos.conf` y `kafka-admin.topicos`', '3.2'],
    ['Consumer groups', '4 grupos, concurrencia por partición', '3.5'],
    ['Clúster RabbitMQ con docker-compose', '`rabbitmq/docker-compose.yml` (2 nodos)', '5.3'],
    ['Kafka con Zookeeper y brokers', '`kafka/docker-compose.yml` (3 + 3)', '5.1'],
    ['Kafka UI', '`kafka/docker-compose.kafka-ui.yml`', '5.2'],
    ['JWT e IDaaS', 'Cognito + API Gateway + Spring Security', '6'],
    ['.gitignore', '`.gitignore` raíz, `frontend/`, `terraform/`', '6.4'],
    ['Despliegue en la nube', '`terraform/` (AWS Academy)', '5.4'],
], [3600, 4060, 1700]));

// ---------- 2. Arquitectura ----------
c.push(H1('2. Arquitectura'));
c.push(P('La Figura 1 muestra la solución desplegada. Los componentes nuevos de esta entrega están marcados en naranjo: el clúster Kafka en su propia EC2, `analitica-ms` y `kafka-admin-ms`. El resto se conserva de las entregas anteriores y solo se extendió.'));
c.push(...FIG('diagrama-arquitectura.png', 'Arquitectura de Talleres360 en AWS Academy (us-east-1). En naranjo, lo agregado con Kafka.'));
c.push(tabla(['Componente', 'Tecnología', 'Responsabilidad'], [
    ['Frontend', 'React 19 + Vite, AWS Amplify', 'Login OAuth 2.0 + PKCE; pestañas según los scopes del token; «Analítica en vivo» y panel «Kafka»'],
    ['IDaaS', 'Amazon Cognito + Lambda Pre Token Generation V2', 'Usuarios, grupos y scopes del access token'],
    ['API Manager', 'API Gateway HTTP API', 'Valida el JWT y el scope de cada ruta; enruta a cada microservicio'],
    ['talleres-ms (8080)', 'Spring Boot 3.5, Java 21', 'Talleres y solicitudes; **productor** de T1; **consumidor** de T2 (catálogo); RabbitMQ'],
    ['analitica-ms (8083) · nuevo', 'Spring Boot 3.5, Java 21', '**Consumidor** de T1 (3 hilos), métricas en vivo, **productor** de T2; monitor del DLT'],
    ['notificaciones-ms (8081)', 'Spring Boot 3.5, Java 21', '**Consumidor** de T2 → alertas de ocupación a aprobadores; RabbitMQ'],
    ['kafka-admin-ms (8084) · nuevo', 'Spring Boot 3.5, `AdminClient`', 'Tópicos, configuración, particiones, consumer groups, offsets y lag por API REST'],
    ['rabbit-admin-ms (8082)', 'Spring Boot 3.5', 'Administración de RabbitMQ (Prueba 2)'],
    ['Kafka', 'Confluent 7.7.1 (Kafka 3.7), docker compose en EC2', '3 Zookeeper + 3 brokers, Kafka UI'],
    ['RabbitMQ', 'RabbitMQ 3.13, docker compose en EC2', '2 nodos en clúster, colas quorum + DLQ'],
    ['Datos', 'RDS PostgreSQL 16', 'Tablas propias de cada microservicio'],
    ['IaC y CI', 'Terraform, GitHub Actions', 'Toda la infraestructura; build y pruebas de los 5 ms y del front en cada push'],
], [2300, 2700, 4360]));
c.push(H2('2.1 Por qué Kafka y no solo RabbitMQ'));
c.push(P('RabbitMQ ya resolvía tareas puntuales (enviar una notificación, emitir un comprobante, auditar): un mensaje, un consumidor, y el mensaje desaparece al confirmarse. La analítica de demanda tiene otras necesidades, y por eso se usan ambos, cada uno donde conviene:'));
c.push(B('**Varios lectores independientes del mismo evento.** El mismo hecho («se aprobó la solicitud 42») lo leen la analítica, el catálogo y las alertas, cada uno a su ritmo y con su propio offset. En Kafka basta con otro consumer group; no hay que duplicar colas.'));
c.push(B('**Historia reprocesable.** T1 retiene 7 días: si cambia la fórmula de demanda se resetean los offsets del grupo y se recalcula todo. Una cola de RabbitMQ no conserva lo ya consumido.'));
c.push(B('**Orden por taller.** Con la clave `tallerId`, todos los eventos de un taller caen en la misma partición y se procesan en orden; la analítica nunca ve una aprobación antes de su solicitud.'));
c.push(B('**Estado actual compacto.** T2 es un tópico *compactado*: guarda el último estado de cada taller, así un consumidor nuevo reconstruye el catálogo completo leyendo desde el principio.'));

// ---------- 3. Diseño de eventos ----------
c.push(H1('3. Diseño de la mensajería con Kafka'));
c.push(...FIG('diagrama-flujo-eventos.png', 'Flujo de eventos: 2 tópicos de negocio, 2 Dead Letter Topics y 4 consumer groups.'));
c.push(H2('3.1 Casos de uso'));
c.push(tabla(['Caso de uso', 'Evento', 'Quién reacciona y cómo'], [
    ['Un aprobador publica un taller', '`TALLER_PUBLICADO` en T1', 'analitica-ms crea la métrica del taller (0 %) y publica su estado en T2'],
    ['Un alumno solicita un cupo', '`SOLICITUD_CREADA` en T1', 'analitica-ms sube la demanda; si cruza un umbral, publica el nuevo nivel en T2'],
    ['Un aprobador aprueba o rechaza', '`SOLICITUD_APROBADA` / `_RECHAZADA` en T1', 'analitica-ms recalcula ocupación, tasa de aprobación y tiempo de resolución'],
    ['La demanda de un taller cambia de nivel', 'estado en T2', 'talleres-ms muestra la insignia en el catálogo; notificaciones-ms alerta a los aprobadores si pasa a ALTA o AGOTADO'],
    ['Llega un mensaje que no se puede procesar', 'copia en `<tópico>.DLT`', 'analitica-ms (monitor) registra la causa y la muestra en el front; el consumidor original sigue'],
], [2600, 2500, 4260]));
c.push(P('Los niveles los calcula `CalculadoraDemanda`: **ocupación** = cupos tomados / cupos totales; **demanda** = (cupos tomados + solicitudes pendientes) / cupos totales. AGOTADO si no quedan cupos; ALTA si ocupación o demanda ≥ 80 %; MEDIA si ≥ 50 %; si no, BAJA. Solo se publica en T2 cuando cambia algo del estado, lo que mantiene el tópico pequeño.'));

c.push(H2('3.2 Tópicos y sus parámetros'));
c.push(P('Los tópicos **no se crean solos** (`auto.create.topics.enable=false`): su política está declarada en `kafka/scripts/topicos.conf` (la aplica el contenedor `kafka-init` al levantar el clúster) y la misma política vive en `kafka-admin.topicos` de `kafka-admin-ms`, que puede re-aplicarla con «Sincronizar política».'));
c.push(tabla(['Tópico', 'Part. × répl.', 'Limpieza y retención', 'Otros parámetros'], [
    ['**T1** `talleres360.solicitudes.eventos`', '3\u00A0×\u00A03', '`delete`, 7 días (`retention.ms=604800000`) y tope de 1 GiB por partición', '`segment.ms` 1 día, `compression.type=lz4`, `min.insync.replicas=2`'],
    ['**T2** `talleres360.ocupacion.talleres`', '3\u00A0×\u00A03', '`compact`: conserva el último valor de cada clave', '`min.compaction.lag.ms` 60 s, `segment.ms` 1 h, `min.cleanable.dirty.ratio=0.1`, `delete.retention.ms` 1 día, `min.insync.replicas=2`'],
    ['`talleres360.solicitudes.eventos.DLT`', '3\u00A0×\u00A03', '`delete`, 14 días', '`min.insync.replicas=2`'],
    ['`talleres360.ocupacion.talleres.DLT`', '3\u00A0×\u00A03', '`delete`, 14 días', '`min.insync.replicas=2`'],
], [2900, 1100, 2660, 2700]));
c.push(H3('Justificación de 3 particiones y 3 réplicas'));
c.push(B('**3 particiones = paralelismo.** Una partición la lee un solo consumidor de un grupo. Con 3, el grupo `talleres360-analitica` corre 3 consumidores en paralelo (uno por partición, Figura 10) y se puede escalar a 3 instancias sin cambiar nada. Más particiones no aportarían con el volumen actual y aumentarían los archivos abiertos y el tiempo de elección de líderes. Con la clave `tallerId` el orden por taller se conserva.'));
c.push(B('**3 réplicas = tolerancia a fallos.** Cada partición vive en los 3 brokers (1 líder + 2 seguidores), cada uno con un líder distinto, así la carga se reparte. Con `acks=all` y `min.insync.replicas=2`, si cae un broker se sigue **leyendo y escribiendo** sin perder datos (demostrado en la sección 7.3); si cayeran dos, el productor recibe `NotEnoughReplicas` y prefiere no escribir antes que arriesgar perder un mensaje.'));
c.push(B('**`delete` vs `compact`.** T1 es una historia de hechos: interesa la secuencia completa por un tiempo, por eso se borra por antigüedad. T2 es un estado: solo importa el último valor por taller, por eso se compacta.'));
c.push(B('**DLT con 14 días** (el doble que T1): hay tiempo de revisar y reprocesar un mensaje fallido aunque su original ya haya expirado.'));

c.push(H2('3.3 Contratos (DTO)'));
c.push(P('Los mensajes son JSON, con clave = `tallerId` (texto). Los DTO son `record` de Java con Bean Validation, versionados (`version`) y con `eventoId` único para la idempotencia. El productor no agrega cabeceras con el nombre de la clase Java (`spring.json.add.type.headers=false`): el contrato es el JSON, no el tipo interno de cada servicio.'));
c.push(tabla(['SolicitudEventoDTO (T1)', 'OcupacionTallerDTO (T2)'], [
    ['`eventoId` (UUID), `version`\n`tipo`: TALLER_PUBLICADO · SOLICITUD_CREADA · SOLICITUD_APROBADA · SOLICITUD_RECHAZADA\n`ocurridoEn`, `origen`\n`tallerId`, `tallerNombre`, `categoria`\n`cuposTotales`, `cuposDisponibles` (≥ 0)\n`solicitudId`, `estadoSolicitud`, `fechaSolicitud`',
     '`eventoId` (= «ocupacion:» + evento de origen), `version`\n`eventoOrigenId`, `tallerId`, `tallerNombre`\n`cuposTotales`, `cuposDisponibles`, `pendientes`\n`ocupacionPct` (0–100), `demandaPct`\n`nivelDemanda`: BAJA · MEDIA · ALTA · AGOTADO\n`nivelAnterior`, `calculadoEn`'],
], [4680, 4680]));

c.push(H2('3.4 Productores'));
c.push(B('**talleres-ms → T1.** El servicio de negocio no conoce Kafka: publica un evento de dominio y `PublicadorStreaming` lo envía **después del commit** de la transacción. Si Kafka no responde, la solicitud igual queda registrada (`max.block.ms` = 5 s) y el error se registra en el log.'));
c.push(B('**analitica-ms → T2.** Envío síncrono dentro del procesamiento del evento: si falla, el consumidor de T1 lo reintenta y el offset no avanza.'));
c.push(B('**Garantías:** `acks=all`, `enable.idempotence=true` (los reintentos no duplican mensajes), `retries=10`, `max.in.flight.requests.per.connection=5` (máximo compatible con idempotencia, conserva el orden), lotes de 10 ms con `lz4`. El callback registra tópico, partición y offset de cada envío.'));
c.push(...CODIGO([
    'kafka.producer:  acks: all   retries: 10   compression-type: lz4',
    '  properties: enable.idempotence: true   max.in.flight.requests.per.connection: 5',
    '              linger.ms: 10   max.block.ms: 5000   spring.json.add.type.headers: false',
]));

c.push(H2('3.5 Consumidores y consumer groups'));
c.push(tabla(['Consumer group', 'Microservicio', 'Lee', 'Para qué'], [
    ['`talleres360-analitica`', 'analitica-ms (concurrencia 3)', 'T1', 'Métricas en vivo y estado de ocupación'],
    ['`talleres360-catalogo`', 'talleres-ms', 'T2', 'Insignia de demanda en el catálogo'],
    ['`talleres360-alertas-ocupacion`', 'notificaciones-ms', 'T2', 'Alerta a aprobadores al pasar a ALTA o AGOTADO'],
    ['`talleres360-monitor-dlt`', 'analitica-ms', 'ambos `.DLT`', 'Registrar mensajes fallidos y su causa'],
], [2900, 2300, 1300, 2860]));
c.push(P('Como T2 lo leen **dos grupos distintos**, cada uno recibe todos los mensajes con su propio offset: el catálogo y las alertas avanzan de forma independiente. Dentro de un grupo, en cambio, Kafka reparte las particiones entre sus consumidores.'));
c.push(B('**Commit manual por registro** (`enable-auto-commit=false`, `ack-mode: record`): el offset se confirma solo después de procesar → *at-least-once*.'));
c.push(B('**Idempotencia:** cada servicio guarda los `eventoId` ya procesados; si Kafka reentrega un mensaje (por un rebalanceo, por ejemplo), se ignora.'));
c.push(B('**`isolation.level=read_committed`** y **`CooperativeStickyAssignor`**: al entrar o salir un consumidor solo se mueven las particiones necesarias; el resto sigue procesando sin pausa.'));
c.push(B('**`auto-offset-reset`:** `earliest` en el catálogo y la analítica (un grupo nuevo reconstruye el estado desde la historia) y `latest` en las alertas (no se reenvían alertas viejas al desplegar).'));

c.push(H2('3.6 Manejo de errores, validación y logging'));
c.push(tabla(['Situación', 'Qué pasa', 'Dónde'], [
    ['Mensaje que no es JSON', '`ErrorHandlingDeserializer` lo convierte en error manejable: va al DLT en el 1.er intento y la partición sigue avanzando', 'configuración del consumidor'],
    ['Evento con datos inválidos', '`ValidadorEventos` (Bean Validation) lanza `EventoInvalidoException`, marcada **no reintentable** → DLT de inmediato', '`streaming/consumidor`'],
    ['Error transitorio (BD caída, timeout)', '`DefaultErrorHandler` reintenta 3 veces con backoff exponencial **1 s → 2 s → 4 s**; si se agotan, va al DLT', '`KafkaErrorConfig`'],
    ['Envío al DLT', '`DeadLetterPublishingRecoverer` a `<tópico>.DLT`, **misma partición**, con cabeceras de la excepción, tópico, partición y offset originales', '`KafkaErrorConfig`'],
    ['Seguimiento', '`ContextoLog` pone en el MDC tópico, partición, offset, clave y `eventoId`: cada línea de log del procesamiento los incluye', '`streaming/consumidor`'],
], [2300, 5000, 2060]));
c.push(P('Los logs usan prefijos fijos para filtrarlos en CloudWatch: `[KAFKA-PRODUCTOR]`, `[KAFKA-CONSUMIDOR]`, `[KAFKA-ERROR]` y `[KAFKA-DLT]` (Figura 19). Que los errores permanentes **no** se reintenten es intencional: reintentar un JSON mal formado no lo arregla y solo atrasa a los mensajes que vienen detrás en la misma partición.'));

// ---------- 4. kafka-admin-ms ----------
c.push(H1('4. Microservicio administrador de Kafka'));
c.push(P('`kafka-admin-ms` usa el `AdminClient` de Kafka para operar el clúster por API REST. Todas las rutas exigen el scope `streaming/admin` (solo el grupo *administradores*), validado dos veces: en API Gateway y con `@PreAuthorize` en el servicio.'));
c.push(tabla(['Método y ruta', 'Operación'], [
    ['GET `/api/kafka/cluster`', 'Id del clúster, controlador, brokers (líderes y réplicas de cada uno), particiones sub-replicadas'],
    ['GET `/api/kafka/topicos` · `/{t}`', 'Tópicos con particiones, réplicas, limpieza, retención, min ISR y mensajes; detalle con líder, réplicas, ISR, offsets y configuración'],
    ['POST `/api/kafka/topicos`', 'Crear tópico (nombre validado, 1–30 particiones, 1–3 réplicas, configuración) → 201'],
    ['PUT `/api/kafka/topicos/{t}/configuracion`', 'Modificar o restablecer claves (`incrementalAlterConfigs`), solo las de una lista permitida'],
    ['POST `/api/kafka/topicos/{t}/particiones`', 'Aumentar particiones (reducir → 400: Kafka no lo permite)'],
    ['DELETE `/api/kafka/topicos/{t}`', 'Eliminar (409 si es un tópico del sistema)'],
    ['POST `/api/kafka/topicos/sincronizar`', 'Aplicar la política declarada (crea lo que falta y corrige configuración); idempotente'],
    ['GET `/api/kafka/topicos/{t}/mensajes`', 'Últimos mensajes con cabeceras (visor sin consumer group: `assign` manual, no confirma offsets)'],
    ['GET `/api/kafka/grupos` · `/{g}`', 'Consumer groups: estado, miembros, partición de cada consumidor, offset confirmado, offset final y **lag**'],
    ['POST `/api/kafka/grupos/{g}/offsets`', 'Reset a EARLIEST / LATEST / TIMESTAMP (409 si el grupo tiene consumidores activos)'],
    ['DELETE `/api/kafka/grupos/{g}`', 'Eliminar un grupo sin consumidores'],
    ['POST `/api/kafka/mensajes`', 'Publicar mensajes de prueba (p. ej. JSON inválido para ver el DLT)'],
], [3700, 5660]));
c.push(P('**Reglas de seguridad operativa:** los tópicos de la topología están protegidos contra borrado; no se puede activar `unclean.leader.election.enable` ni otras claves fuera de la lista (`kafka-admin.claves-editables`); el reset de offsets exige el grupo vacío (mover los offsets de un grupo activo provocaría reprocesos o pérdidas); y crear o ampliar un tópico **espera** a que sus metadatos se propaguen a los 3 brokers antes de responder. Los errores responden con un cuerpo uniforme (`ApiError`) y un código claro: 400 entrada inválida, 404 inexistente, 409 regla de negocio, 502 Kafka no disponible. La Figura 16 muestra estas respuestas contra el clúster real.'));
c.push(P('El frontend ofrece la pestaña **«Kafka»** (Figuras 13 a 15) sobre esta API: brokers y líderes, tópicos con su política, detalle de particiones e ISR, configuración editable, visor de mensajes (incluido el DLT con su causa), consumer groups con lag por partición, reset de offsets y publicación de mensajes de prueba.'));

// ---------- 5. Infraestructura ----------
c.push(H1('5. Infraestructura con docker-compose y despliegue en AWS'));
c.push(H2('5.1 Kafka: 3 Zookeeper + 3 brokers'));
c.push(P('`kafka/docker-compose.yml` levanta un ensemble de **3 Zookeeper** (`cp-zookeeper` 7.7.1) y **3 brokers** (`cp-kafka` 7.7.1, Kafka 3.7). Los brokers arrancan solo cuando los 3 Zookeeper están sanos (`healthcheck` + `depends_on`), y un servicio `kafka-init` crea los tópicos con `crear-topicos.sh` una vez que los 3 brokers responden.'));
c.push(B('**Zookeeper decide por mayoría:** con 3 nodos basta que respondan 2 (quórum), así que tolera la caída de uno. Con 2 nodos la caída de cualquiera lo detendría, por eso el número es impar.'));
c.push(B('**Listeners separados:** `INTERNAL` (`kafka-N:29092`) para la replicación entre brokers y Kafka UI, y `EXTERNAL` (`KAFKA_HOST:9092/9093/9094`) para los microservicios. En AWS, `KAFKA_HOST` es la IP privada de la EC2.'));
c.push(B('**Valores por defecto seguros del clúster:** `default.replication.factor=3`, `min.insync.replicas=2`, `unclean.leader.election.enable=false` (nunca es líder una réplica atrasada), `auto.create.topics.enable=false`; `__consumer_offsets` y el log de transacciones también con 3 réplicas.'));
c.push(...CODIGO([
    '$ docker compose up -d                                  # 3 ZK sanos → 3 brokers sanos → kafka-init crea los tópicos',
    '$ docker compose -f docker-compose.kafka-ui.yml up -d   # Kafka UI en :8090',
    '$ scripts/estado.sh                                     # brokers, tópicos, sub-replicadas, grupos y lag',
]));
c.push(H2('5.2 Kafka UI'));
c.push(P('Kafka UI (provectuslabs 0.7.2) se conecta al clúster por el listener interno y queda protegido con **login de formulario** (usuario y contraseña desde variables de entorno, nunca en el repositorio). Permite ver brokers, tópicos, particiones, mensajes, configuración y consumer groups con su lag (Figuras 4 a 10). Su puerto 8090 solo está abierto al rango del administrador (variable `cidr_admin` de Terraform).'));
c.push(H2('5.3 RabbitMQ: clúster de 2 nodos'));
c.push(P('Se mantiene el clúster de la Prueba 2 (`rabbitmq/docker-compose.yml`): 2 nodos con la misma *Erlang cookie* que forman `talleres360-cluster`, colas **quorum** replicadas en ambos nodos, exchange **topic** `talleres360.eventos` (notificaciones y auditoría), exchange **direct** `talleres360.documentos` (comprobantes) y exchange **direct** `talleres360.dlx` con una DLQ por cola. La Figura 23 muestra su estado en AWS. Kafka y RabbitMQ conviven: cada evento de una solicitud sale por RabbitMQ (tareas puntuales: notificar, emitir el comprobante, auditar) y por Kafka (stream de hechos para la analítica).'));
c.push(H2('5.4 Despliegue en AWS con Terraform'));
c.push(B('`terraform/kafka.tf`: EC2 **t3.large** con Docker; su `user_data` (comprimido con gzip para no pasar el límite de 16 KB) escribe los archivos de `kafka/` en `/opt/talleres360-kafka` y levanta el clúster y Kafka UI. Grupo de seguridad: 9092–9094 solo desde los microservicios; 8090 y 22 solo desde el rango del administrador (`cidr_admin`).'));
c.push(B('`terraform/ecs.tf`: 5 servicios Fargate con imágenes en ECR y logs en CloudWatch; reciben `KAFKA_BOOTSTRAP_SERVERS` con los 3 brokers.'));
c.push(B('`terraform/apigateway.tf` y `locals.tf`: rutas nuevas `/api/analitica/*` (scope `analitica/read`), `/api/notificaciones/alertas` y `/api/kafka/*` (scope `streaming/admin`).'));
c.push(B('`terraform/cognito.tf` y la Lambda: resource servers `analitica` y `streaming`; los aprobadores reciben `analitica/read`, los administradores además `streaming/admin`.'));
c.push(B('CI con GitHub Actions: compila y prueba los 5 microservicios (matriz) y el frontend en cada push; los despliegues son manuales porque las credenciales del laboratorio son temporales.'));
c.push(P('Con el laboratorio activo, `terraform apply` crea todo (96 recursos) y `scripts/publicar-ecs.sh` y `scripts/deploy-frontend.sh` publican el código. La Figura 22 lista lo desplegado.'));

// ---------- 6. Seguridad ----------
c.push(H1('6. Seguridad: IDaaS y JWT'));
c.push(H2('6.1 Autenticación con Cognito (OAuth 2.0 / OIDC)'));
c.push(P('El frontend usa el flujo **Authorization Code con PKCE** contra la Hosted UI de Cognito (Figura 21): no maneja contraseñas ni guarda secretos de cliente. Cognito emite un **access token JWT** firmado (RS256) cuyo claim `scope` lo completa una Lambda *Pre Token Generation V2* según el grupo del usuario:'));
c.push(tabla(['Grupo', 'Scopes del token', 'Qué ve en el front'], [
    ['solicitantes', '`talleres/read` `solicitudes/create` `notificaciones/read`', 'Catálogo con insignias de demanda, sus solicitudes y notificaciones'],
    ['aprobadores', '`talleres/read` `talleres/write` `solicitudes/read` `solicitudes/approve` `analitica/read`', 'Además: aprobar, publicar talleres, «Analítica en vivo»'],
    ['administradores', '`talleres/read` `solicitudes/read` `analitica/read` `mensajeria/admin` `streaming/admin`', 'Además: auditoría, panel RabbitMQ y panel Kafka'],
], [1700, 4100, 3560]));
c.push(H2('6.2 Autorización en dos capas'));
c.push(B('**API Gateway (API Manager):** un *JWT authorizer* valida firma (JWKS de Cognito), emisor, audiencia y expiración, y cada ruta exige su scope. Una petición sin token o con el scope equivocado no llega a los microservicios (401/403).'));
c.push(B('**Spring Security en cada microservicio:** *resource server* que vuelve a validar el JWT (incluido el `client_id`) y `@PreAuthorize("hasAuthority(\'SCOPE_streaming/admin\')")` en cada endpoint. Si alguien llegara al servicio sin pasar por el gateway, igual se rechaza.'));
c.push(P('La Figura 20 lo verifica contra AWS: el solicitante recibe 403 en `/api/kafka` y en la analítica; el aprobador 200 en la analítica y 403 en Kafka; el administrador 200; sin token o con un token alterado, 401.'));
c.push(H2('6.3 Seguridad de la infraestructura'));
c.push(B('Los puertos de los brokers (Kafka 9092–9094, AMQP de RabbitMQ) solo aceptan conexiones desde el grupo de seguridad de las tareas ECS.'));
c.push(B('Kafka UI y la consola de RabbitMQ con usuario y contraseña, abiertas solo al rango del administrador.'));
c.push(B('Contraseñas por variables de Terraform (`sensitive`) o secrets de GitHub Actions; nunca en el código.'));
c.push(H2('6.4 .gitignore'));
c.push(P('El `.gitignore` de la raíz excluye dependencias y compilados (`node_modules/`, `target/`, `dist/`), toda configuración local con secretos (`.env`, `.env.*`, `application-local.properties`; solo se versionan los `*.example`), llaves y almacenes (`*.pem`, `*.key`, `*.p12`, `*.jks`), el estado de Terraform (`*.tfstate*`, `.terraform/`, `*.tfvars`) y archivos del sistema y del IDE. Cada carpeta tiene además el suyo (`terraform/` excluye también los planes `*.out` y los respaldos `*.bak`; cada microservicio, `target/` y `.env`). Se comprobó con `git check-ignore` que el estado de Terraform, los `.env` locales y el build del front no se suben.'));

// ---------- 7. Pruebas y evidencias ----------
c.push(H1('7. Pruebas y evidencias'));
c.push(H2('7.1 Pruebas automatizadas'));
c.push(tabla(['Microservicio', 'Pruebas', 'Qué cubren (lo nuevo de esta entrega)'], [
    ['talleres-ms', '24', 'Productor de T1 (tópico y clave `tallerId`, sin datos personales en el contrato, Kafka sin responder no propaga el error), consumidor de T2 e insignia de demanda'],
    ['analitica-ms', '14', '**Kafka embebido:** evento válido → métrica → T2; JSON ilegible y evento inválido → DLT sin trabar la partición; **error transitorio reintentado y procesado al 3.er intento**; cálculo de demanda'],
    ['notificaciones-ms', '14', 'Alertas solo al pasar a ALTA o AGOTADO, sin duplicar por `eventoId`'],
    ['kafka-admin-ms', '9', '**Clúster embebido de 3 brokers:** crear 3 × 3 con ISR completo, modificar y restablecer configuración, aumentar particiones, tópicos protegidos, sincronizar, lag y reset de offsets; validación y seguridad de la API'],
    ['rabbit-admin-ms', '14', 'Administración de RabbitMQ (Prueba 2)'],
    ['**Total**', '**75**', 'Todas en verde en GitHub Actions'],
], [2000, 1000, 6360]));
c.push(H2('7.2 Flujo de negocio en AWS'));
c.push(P('Se generó actividad real con 9 solicitantes (8 alumnos de prueba y el usuario solicitante), 1 aprobador y 1 administrador sobre 10 talleres (31 solicitudes, 21 aprobadas, 4 rechazadas). Las figuras muestran el resultado visto desde Kafka UI, desde el frontend y desde la línea de comandos.'));
c.push(...FIG('term-kafka-cluster.png', 'Estado del clúster en la EC2: líder y seguidores de Zookeeper, 3 brokers y los tópicos con ISR completo (3 de 3).', 6.5));
c.push(...FIG('kui-brokers.png', 'Kafka UI · Brokers: 3 brokers, controlador activo, 0 réplicas fuera de sincronía y líderes repartidos.'));
c.push(...FIG('kui-topicos.png', 'Kafka UI · Tópicos: los 4 tópicos con 3 particiones, factor de replicación 3 y 0 réplicas desincronizadas.'));
c.push(...FIG('kui-topico-t1.png', 'Kafka UI · T1: cada partición con un líder distinto y 9 de 9 réplicas en sincronía.'));
c.push(...FIG('kui-topico-t2-config.png', 'Kafka UI · Configuración de T2: `cleanup.policy=compact`, `min.insync.replicas=2`.', 6.5, 7));
c.push(...FIG('kui-mensajes-t1.png', 'Kafka UI · Mensajes de T1: partición, offset, clave (tallerId) y valor JSON; se ven también los dos mensajes de prueba que terminaron en el DLT.'));
c.push(...FIG('kui-grupos.png', 'Kafka UI · Los 4 consumer groups en estado STABLE.'));
c.push(...FIG('kui-grupo-analitica.png', 'Kafka UI · Grupo `talleres360-analitica`: 3 consumidores, uno por partición, con offset actual = offset final (lag 0).'));
c.push(...FIG('front-analitica.png', 'Frontend · «Analítica en vivo» (administrador): indicadores, reparto por partición, demanda por taller, stream de eventos con partición/offset/latencia, alertas de ocupación y mensajes del DLT con su causa.', 6.0, 8.6));
c.push(...FIG('front-catalogo.png', 'Frontend · Catálogo visto por un alumno: insignias de demanda alimentadas por T2 (baja, media, agotado).', 6.0, 8.6));
c.push(...FIG('front-kafka.png', 'Frontend · Panel «Kafka» (kafka-admin-ms): brokers, tópicos con su política y consumer groups con lag.', 6.3, 8.6));
c.push(...FIG('front-kafka-topico.png', 'Frontend · Detalle de T1: líder y réplicas por partición, configuración editable y últimos mensajes.', 6.0, 8.6));
c.push(...FIG('front-kafka-grupo.png', 'Frontend · Detalle del grupo `talleres360-analitica`: consumidor, offset confirmado, offset final y lag de cada partición.'));
c.push(...FIG('term-admin-api.png', 'API de kafka-admin-ms en AWS: crear, configurar y ampliar un tópico de prueba; rechazos por reducir particiones (400), clave no permitida (400), borrar un tópico del sistema (409) y resetear un grupo activo (409); limpieza final.', 6.5));
c.push(H2('7.3 Tolerancia a fallos: caída de un broker'));
c.push(P('Con el sistema en uso se detuvo `kafka-2` en la EC2. Resultado (Figuras 17 y 18):'));
c.push(N('El ISR de cada partición bajó de 3 a 2 y los líderes que estaban en el broker 2 pasaron a otro broker (P0: líder 2 → 3) en segundos, sin intervención.'));
c.push(N('Un productor con `acks=all` siguió escribiendo: `min.insync.replicas=2` se cumple con las 2 réplicas vivas.'));
c.push(N('El flujo de negocio completo siguió funcionando por el API Gateway: se publicó un taller, se solicitó y se aprobó; analitica-ms consumió los 3 eventos (94–483 ms) y el catálogo se actualizó.'));
c.push(N('Los consumer groups siguieron STABLE con lag 0.'));
c.push(N('Al iniciar `kafka-2`, se puso al día y volvió al ISR en 10 s (0 particiones sub-replicadas). Una elección de líder preferido le devolvió sus particiones y la carga quedó otra vez repartida 5/5/5 (Figura 13).'));
c.push(...FIG('term-caida-broker.png', 'Demostración en la EC2: broker 2 detenido (ISR 3,1), escritura con acks=all, grupos sin lag, recuperación del ISR (3,1,2) y elección de líder preferido.', 6.5));
c.push(...FIG('term-api-durante-caida.png', 'Con el broker 2 caído, el flujo publicar → solicitar → aprobar funciona y analitica-ms consume los eventos; kafka-admin-ms reporta 2 brokers y 15 particiones sub-replicadas.', 6.5));
c.push(H2('7.4 Logs, reintentos y Dead Letter Topic'));
c.push(...FIG('term-logs-kafka.png', 'CloudWatch: traza de un mismo evento por los 3 microservicios (produce T1 → consume → produce T2 → catálogo y alertas); errores permanentes enviados al DLT; y prueba del reintento con backoff ante un error transitorio.', 6.5));
c.push(H2('7.5 Seguridad'));
c.push(...FIG('term-seguridad-jwt.png', 'Scopes del token por grupo y respuestas del API Gateway: 200, 403 (scope insuficiente) y 401 (sin token o token alterado).', 6.5));
c.push(...FIG('cognito-login.png', 'Hosted UI de Amazon Cognito (OAuth 2.0 / OIDC, Authorization Code + PKCE).', 3.2));
c.push(H2('7.6 Infraestructura y RabbitMQ'));
c.push(...FIG('term-aws-infra.png', 'AWS CLI: 5 servicios ECS Fargate en ejecución, EC2 de Kafka y de RabbitMQ, rutas de API Gateway con JWT y scope, grupos de Cognito y RDS.', 6.5));
c.push(...FIG('term-rabbitmq.png', 'Clúster RabbitMQ de 2 nodos: exchanges topic y direct, 3 colas quorum de negocio con su DLQ (más la de mensajes no enrutables) y sus bindings.', 6.0));

// ---------- 8. Monitoreo ----------
c.push(H1('8. Monitoreo y operación'));
c.push(P('El indicador más importante de un consumidor Kafka es el **lag**: cuántos mensajes de una partición aún no procesa el grupo (offset final − offset confirmado). Un lag que crece significa que el consumidor no da abasto o está detenido; un lag que no baja en una partición puntual suele ser un mensaje que se reintenta.'));
c.push(tabla(['Qué mirar', 'Dónde', 'Valor sano', 'Qué hacer si no'], [
    ['Lag por grupo y partición', 'Panel Kafka, Kafka UI, `kafka-consumer-groups --describe`', '0 o bajando', 'Escalar consumidores (hasta 3 por las 3 particiones) o revisar errores en los logs'],
    ['Particiones sub-replicadas (URP)', 'Panel Kafka, Kafka UI · Brokers, `--under-replicated-partitions`', '0', 'Un broker caído o lento: revisar contenedor y disco'],
    ['Líderes por broker', 'Panel Kafka, Kafka UI', 'repartidos', 'Elección de líder preferido (`kafka-leader-election`)'],
    ['Mensajes en el DLT', 'Analítica en vivo, visor del panel Kafka', '0', 'Leer la causa en las cabeceras, corregir y republicar'],
    ['Latencia productor → consumidor', 'Analítica en vivo (por partición)', 'decenas de ms', 'Revisar carga del consumidor o de la BD'],
    ['Estado del grupo', 'Panel Kafka, Kafka UI', 'STABLE', 'REBALANCING prolongado: consumidores que entran y salen'],
], [2300, 2600, 1300, 3160]));
c.push(P('**Reprocesar la historia:** como T1 retiene 7 días, si se corrige un cálculo basta con detener analitica-ms, resetear el offset del grupo a EARLIEST (por la API o el panel) y volver a iniciarlo.'));

// ---------- 9. Conclusiones ----------
c.push(H1('9. Conclusiones'));
c.push(P('Kafka se integró a Talleres360 donde aporta más que RabbitMQ: un stream de hechos que leen varios consumidores independientes, con orden por taller, historia reprocesable y un tópico compactado con el estado actual. El resultado visible es la analítica en vivo, las insignias de demanda del catálogo y las alertas de ocupación; el resultado técnico es un clúster de 3 Zookeeper y 3 brokers que, como se demostró en AWS, sigue leyendo y escribiendo sin pérdida cuando cae un broker.'));
c.push(P('Las decisiones que más pesaron fueron: replicación 3 con `min.insync.replicas=2` y `acks=all` (durabilidad sin perder disponibilidad ante un fallo), clave = `tallerId` (orden donde importa), commit manual con idempotencia (at-least-once sin duplicar efectos) y separar errores transitorios de permanentes (reintentar solo lo que puede sanar, y mandar el resto al DLT sin trabar la partición). La administración quedó en un microservicio propio con reglas que impiden operaciones peligrosas, y todo está protegido por Cognito con scopes revisados en el gateway y en cada servicio.'));
c.push(P('**Mejoras posibles:** pasar a KRaft (Kafka sin Zookeeper, el modo por defecto desde Kafka 4) cuando la pauta lo permita; repartir los brokers en EC2 o zonas distintas (hoy comparten máquina por el límite del laboratorio, así que la caída de la EC2 sí detiene el clúster); usar Schema Registry para versionar los contratos; y exportar métricas de lag a CloudWatch con alarmas.'));
c.push(H2('Anexo: cómo ejecutar'));
c.push(...CODIGO([
    '# Kafka + Kafka UI en local',
    'cd kafka && cp .env.example .env && docker compose up -d',
    'docker compose -f docker-compose.kafka-ui.yml up -d          # http://localhost:8090',
    '# RabbitMQ',
    'cd ../rabbitmq && docker compose up -d',
    '# Microservicios (cada uno) y frontend',
    'mvn -f backend/<ms> spring-boot:run      |   cd frontend && npm ci && npm run dev',
    '# Pruebas',
    'for m in talleres-ms notificaciones-ms rabbit-admin-ms analitica-ms kafka-admin-ms; do mvn -f backend/$m test; done',
    '# AWS Academy',
    'cd terraform && terraform apply && scripts/publicar-ecs.sh && scripts/deploy-frontend.sh',
]));

// ---------- índice ----------
// Páginas calculadas por Microsoft Word (carta, Arial) al exportar este mismo documento a PDF.
// Si cambia el contenido, revisar los números: en Word, exportar a PDF y comparar.
const PAGINAS = {
    '1. Introducción': 3, '1.1 Mapa de requisitos de la pauta': 3, '2. Arquitectura': 5, '2.1 Por qué Kafka y no solo RabbitMQ': 6,
    '3. Diseño de la mensajería con Kafka': 7, '3.1 Casos de uso': 7, '3.2 Tópicos y sus parámetros': 7, '3.3 Contratos (DTO)': 8,
    '3.4 Productores': 9, '3.5 Consumidores y consumer groups': 9, '3.6 Manejo de errores, validación y logging': 10,
    '4. Microservicio administrador de Kafka': 11, '5. Infraestructura con docker-compose y despliegue en AWS': 12,
    '5.1 Kafka: 3 Zookeeper + 3 brokers': 12, '5.2 Kafka UI': 12, '5.3 RabbitMQ: clúster de 2 nodos': 12, '5.4 Despliegue en AWS con Terraform': 13,
    '6. Seguridad: IDaaS y JWT': 14, '6.1 Autenticación con Cognito (OAuth 2.0 / OIDC)': 14, '6.2 Autorización en dos capas': 14,
    '6.3 Seguridad de la infraestructura': 14, '6.4 .gitignore': 14, '7. Pruebas y evidencias': 16, '7.1 Pruebas automatizadas': 16,
    '7.2 Flujo de negocio en AWS': 16, '7.3 Tolerancia a fallos: caída de un broker': 24, '7.4 Logs, reintentos y Dead Letter Topic': 26,
    '7.5 Seguridad': 26, '7.6 Infraestructura y RabbitMQ': 27, '8. Monitoreo y operación': 29, '9. Conclusiones': 30, 'Anexo: cómo ejecutar': 30,
};
const lineasIndice = indice.map(({ t, nivel, id }) => {
    if (!(t in PAGINAS)) throw new Error('falta la página de: ' + t);
    return new Paragraph({
        tabStops: [{ type: TabStopType.RIGHT, position: 9350, leader: 'dot' }], indent: { left: nivel === 2 ? 360 : 0 },
        spacing: { before: nivel === 1 ? 100 : 0, after: 40 },
        children: [new InternalHyperlink({ anchor: id, children: [new TextRun({ text: t, bold: nivel === 1 })] }), new TextRun({ text: '\t' + PAGINAS[t], bold: nivel === 1 })],
    });
});
c.splice(POS_INDICE, 0, ...lineasIndice);

// ---------- documento ----------
const doc = new Document({
    creator: 'Heinrich Werner Gromsch Sanz', title: 'Talleres360 + Apache Kafka — Informe EP5', description: 'DSY1107 Evaluación Parcial N°5',
    styles: {
        default: { document: { run: { font: 'Arial', size: 22, color: '23283A' } } },
        paragraphStyles: [
            { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true,
                run: { font: 'Arial', size: 34, bold: true, color: AZUL }, paragraph: { spacing: { before: 120, after: 200 }, keepNext: true, outlineLevel: 0 } },
            { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true,
                run: { font: 'Arial', size: 27, bold: true, color: '1D2333' }, paragraph: { spacing: { before: 280, after: 120 }, keepNext: true, outlineLevel: 1 } },
            { id: 'Heading3', name: 'Heading 3', basedOn: 'Normal', next: 'Normal', quickFormat: true,
                run: { font: 'Arial', size: 23, bold: true, color: NARANJO }, paragraph: { spacing: { before: 200, after: 80 }, keepNext: true, outlineLevel: 2 } },
        ],
    },
    numbering: { config: [
        { reference: 'vinetas', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 300 } } } },
            { level: 1, format: LevelFormat.BULLET, text: '◦', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 1080, hanging: 300 } } } }] },
        { reference: 'numeros', levels: [{ level: 0, format: LevelFormat.DECIMAL, text: '%1.', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 340 } } } }] },
    ] },
    sections: [{
        properties: { page: { size: { width: 12240, height: 15840 }, margin: { top: 1300, bottom: 1300, left: 1440, right: 1440 } }, titlePage: true },
        headers: { default: new Header({ children: [new Paragraph({ alignment: AlignmentType.RIGHT, children: [new TextRun({ text: 'Talleres360 + Apache Kafka · DSY1107 EP5', size: 16, color: GRIS })] })] }) },
        footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ children: [PageNumber.CURRENT], size: 18, color: GRIS })] })] }) },
        children: c,
    }],
});
Packer.toBuffer(doc).then((buf) => { fs.writeFileSync(SALIDA, buf); console.log('escrito', SALIDA, nFig, 'figuras'); });
