package br.com.caderninho.comum;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextoTest {

    @Test
    void normalizaTiraAcentoMaiusculaEEspacos() {
        assertThat(Texto.normalizar("  Conceição  da SILVA ")).isEqualTo("conceicao da silva");
    }

    @Test
    void nuloViraVazio() {
        assertThat(Texto.normalizar(null)).isEmpty();
    }
}
