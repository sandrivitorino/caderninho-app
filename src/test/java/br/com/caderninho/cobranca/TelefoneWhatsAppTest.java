package br.com.caderninho.cobranca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefoneWhatsAppTest {

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"(11) 98765-4321", "11987654321", "+55 11 98765-4321", "55 11 98765 4321", " 11 9 8765-4321 "})
    void celularComDDD(String digitado) {
        assertThat(TelefoneWhatsApp.normalizar(digitado)).contains("5511987654321");
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"(11) 3456-7890", "1134567890"})
    void fixoComDDD(String digitado) {
        assertThat(TelefoneWhatsApp.normalizar(digitado)).contains("551134567890");
    }

    @ParameterizedTest(name = "\"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"98765-4321", "abc", "123", "+1 415 555 0100 99", "44 11 98765 4321"})
    void invalidoFicaVazio(String digitado) {
        assertThat(TelefoneWhatsApp.normalizar(digitado)).isEmpty();
    }
}
