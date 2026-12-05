package cl.duoc.talleres360.analitica;

import cl.duoc.talleres360.analitica.config.AnaliticaProperties;
import cl.duoc.talleres360.analitica.model.NivelDemanda;
import cl.duoc.talleres360.analitica.service.CalculadoraDemanda;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraDemandaTest {

    private final CalculadoraDemanda calc = new CalculadoraDemanda(
            new AnaliticaProperties(new AnaliticaProperties.Umbrales(50, 80)));

    @Test
    void ocupacionYDemanda() {
        assertThat(CalculadoraDemanda.ocupacionPct(10, 4)).isEqualTo(60);
        assertThat(CalculadoraDemanda.demandaPct(10, 4, 5)).isEqualTo(110);
        assertThat(CalculadoraDemanda.ocupacionPct(0, 0)).isZero();
    }

    @Test
    void clasificaSegunUmbrales() {
        assertThat(calc.clasificar(10, 10, 0)).isEqualTo(NivelDemanda.BAJA);
        assertThat(calc.clasificar(10, 5, 0)).isEqualTo(NivelDemanda.MEDIA);
        // Pocos aprobados pero muchas pendientes: la presión de demanda ya es alta.
        assertThat(calc.clasificar(10, 8, 6)).isEqualTo(NivelDemanda.ALTA);
        assertThat(calc.clasificar(10, 0, 0)).isEqualTo(NivelDemanda.AGOTADO);
    }
}
