package cl.duoc.talleres360.analitica;

import cl.duoc.talleres360.analitica.config.AnaliticaProperties;
import cl.duoc.talleres360.analitica.model.NivelDemanda;
import cl.duoc.talleres360.analitica.repository.ActividadMinutoRepository;
import cl.duoc.talleres360.analitica.repository.EventoProcesadoRepository;
import cl.duoc.talleres360.analitica.repository.MetricaTallerRepository;
import cl.duoc.talleres360.analitica.service.AnaliticaService;
import cl.duoc.talleres360.analitica.service.AnaliticaService.EstadoOcupacion;
import cl.duoc.talleres360.analitica.service.AnaliticaService.HechoSolicitud;
import cl.duoc.talleres360.analitica.service.CalculadoraDemanda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Reglas de la proyección: conteos, niveles, ventana por minuto e idempotencia (con JPA real sobre H2). */
@DataJpaTest
class AnaliticaServiceTest {

    @Autowired
    private MetricaTallerRepository metricas;
    @Autowired
    private ActividadMinutoRepository actividad;
    @Autowired
    private EventoProcesadoRepository procesados;

    private AnaliticaService service;
    private final Instant t0 = Instant.parse("2026-12-05T10:00:10Z");
    private long offset;

    @BeforeEach
    void preparar() {
        service = new AnaliticaService(metricas, actividad, procesados,
                new CalculadoraDemanda(new AnaliticaProperties(new AnaliticaProperties.Umbrales(50, 80))),
                Clock.fixed(t0.plusSeconds(1), ZoneOffset.UTC));
    }

    private HechoSolicitud hecho(String id, String tipo, int disponibles, Instant fechaSolicitud) {
        return new HechoSolicitud(id, tipo, t0, 7L, "Kafka para todos", "Cloud", 5, disponibles, fechaSolicitud,
                1, offset++, "hilo-0");
    }

    @Test
    void cuentaSolicitudesYSubeElNivelDeDemanda() {
        EstadoOcupacion e = service.procesar(hecho("e1", "TALLER_PUBLICADO", 5, null));
        assertThat(e.nivel()).isEqualTo(NivelDemanda.BAJA);

        service.procesar(hecho("e2", "SOLICITUD_CREADA", 5, t0));
        service.procesar(hecho("e3", "SOLICITUD_CREADA", 5, t0));
        e = service.procesar(hecho("e4", "SOLICITUD_CREADA", 5, t0));
        assertThat(e.pendientes()).isEqualTo(3);
        assertThat(e.demandaPct()).isEqualTo(60);
        assertThat(e.nivel()).isEqualTo(NivelDemanda.MEDIA);
        assertThat(e.nivelAnterior()).isEqualTo(NivelDemanda.BAJA);
        assertThat(e.cambioDeNivel()).isTrue();

        service.procesar(hecho("e5", "SOLICITUD_APROBADA", 4, t0.minusSeconds(30)));
        e = service.procesar(hecho("e6", "SOLICITUD_CREADA", 4, t0));
        assertThat(e.nivel()).isEqualTo(NivelDemanda.ALTA);   // (1 tomado + 3 pendientes) / 5 = 80 %

        var m = metricas.findById(7L).orElseThrow();
        assertThat(m.getSolicitudesTotales()).isEqualTo(4);
        assertThat(m.getAprobadas()).isEqualTo(1);
        assertThat(m.getSegundosResolucionTotal()).isEqualTo(30);
        assertThat(actividad.findById(t0.truncatedTo(ChronoUnit.MINUTES)).orElseThrow().getCreadas()).isEqualTo(4);
    }

    @Test
    void unEventoRepetidoNoSeCuentaDosVeces() {
        service.procesar(hecho("dup", "SOLICITUD_CREADA", 5, t0));
        EstadoOcupacion segunda = service.procesar(hecho("dup", "SOLICITUD_CREADA", 5, t0));

        assertThat(segunda.duplicado()).isTrue();
        assertThat(metricas.findById(7L).orElseThrow().getSolicitudesTotales()).isEqualTo(1);
        assertThat(procesados.count()).isEqualTo(1);
    }

    @Test
    void sinCuposQuedaAgotado() {
        service.procesar(hecho("a1", "SOLICITUD_CREADA", 1, t0));
        EstadoOcupacion e = service.procesar(hecho("a2", "SOLICITUD_APROBADA", 0, t0));
        assertThat(e.nivel()).isEqualTo(NivelDemanda.AGOTADO);
        assertThat(e.ocupacionPct()).isEqualTo(100);
    }

    @Test
    void registraParticionOffsetYLatencia() {
        service.procesar(hecho("l1", "SOLICITUD_CREADA", 5, t0));
        var p = procesados.findById("l1").orElseThrow();
        assertThat(p.getParticion()).isEqualTo(1);
        assertThat(p.getLatenciaMs()).isEqualTo(1000);
    }
}
