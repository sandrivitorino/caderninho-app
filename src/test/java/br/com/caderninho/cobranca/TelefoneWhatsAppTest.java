package br.com.caderninho.cobranca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefoneWhatsAppTest {

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"(73) 98123-5678", "73981235678", "+55 73 98123-5678", "55 73 98123 5678",
            " 73 9 8123-5678 ", "(73) 8123-5678", "7381235678", "+55 73 8123-5678"})
    void celularEmVariosFormatos(String digitado) {
        assertThat(TelefoneWhatsApp.formatar(digitado)).contains("(73) 98123-5678");
        assertThat(TelefoneWhatsApp.normalizar(digitado)).contains("5573981235678");
    }

    @Test
    void dddCinquentaECincoNaoPerdeODdd() {
        // DDD 55 (Rio Grande do Sul) sem o código do país: 11 dígitos, o 55 é DDD.
        assertThat(TelefoneWhatsApp.formatar("(55) 99876-5432")).contains("(55) 99876-5432");
        assertThat(TelefoneWhatsApp.normalizar("(55) 99876-5432")).contains("5555998765432");
    }

    @ParameterizedTest(name = "\"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"(11) 3456-7890", "1134567890", "98765-4321", "abc", "123", "119876543210",
            "(01) 98765-4321", "(10) 98765-4321", "(73) 88123-5678", "+1 415 555 0100 99", "44 11 98765 4321"})
    void invalidoFicaVazio(String digitado) {
        assertThat(TelefoneWhatsApp.formatar(digitado)).isEmpty();
        assertThat(TelefoneWhatsApp.normalizar(digitado)).isEmpty();
    }
}
