package br.com.caderninho.comum;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DinheiroTest {

    @Test
    void formataEmReaisComEspacoComum() {
        assertThat(Dinheiro.formatar(new BigDecimal("1230"))).isEqualTo("R$ 1.230,00");
    }

    @Test
    void formataCentavos() {
        assertThat(Dinheiro.formatar(new BigDecimal("85.5"))).isEqualTo("R$ 85,50");
    }

    @Test
    void formataNegativo() {
        assertThat(Dinheiro.formatar(new BigDecimal("-20"))).isEqualTo("-R$ 20,00");
    }

    @Test
    void numeroSemSimbolo() {
        assertThat(Dinheiro.numero(new BigDecimal("1230"))).isEqualTo("1.230,00");
    }
}
