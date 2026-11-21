package br.com.caderninho.extrato;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenExtratoTest {

    @Test
    void tokensSaoDiferentesETem43Caracteres() {
        String a = TokenExtrato.novo();
        String b = TokenExtrato.novo();

        assertThat(a).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(b).hasSize(43);
        assertThat(a).isNotEqualTo(b);
    }
}
