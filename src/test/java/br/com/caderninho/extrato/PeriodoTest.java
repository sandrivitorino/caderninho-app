package br.com.caderninho.extrato;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PeriodoTest {

    private static final LocalDate SEXTA = LocalDate.of(2026, 11, 20);

    @Test
    void periodos() {
        assertThat(Periodo.HOJE.inicio(SEXTA)).isEqualTo(SEXTA);
        assertThat(Periodo.HOJE.fim(SEXTA)).isEqualTo(SEXTA);
        // A semana começa na segunda.
        assertThat(Periodo.SEMANA.inicio(SEXTA)).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(Periodo.SEMANA.fim(SEXTA)).isEqualTo(SEXTA);
        assertThat(Periodo.MES.inicio(SEXTA)).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(Periodo.MES_PASSADO.inicio(SEXTA)).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(Periodo.MES_PASSADO.fim(SEXTA)).isEqualTo(LocalDate.of(2026, 10, 31));
    }

    @Test
    void segundaFeiraEhOInicioDaSemana() {
        LocalDate segunda = LocalDate.of(2026, 11, 23);
        assertThat(Periodo.SEMANA.inicio(segunda)).isEqualTo(segunda);
    }

    @Test
    void parametroDaTela() {
        assertThat(Periodo.doParametro("mes-passado")).isEqualTo(Periodo.MES_PASSADO);
        assertThat(Periodo.doParametro("semana")).isEqualTo(Periodo.SEMANA);
        assertThat(Periodo.doParametro(null)).isEqualTo(Periodo.HOJE);
        assertThat(Periodo.doParametro("qualquer")).isEqualTo(Periodo.HOJE);
        assertThat(Periodo.MES_PASSADO.parametro()).isEqualTo("mes-passado");
        assertThat(Periodo.MES.rotulo()).isEqualTo("Este mês");
    }
}
