package br.com.caderninho.cobranca;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class MensagemCobrancaTest {

    static final String MODELO_PADRAO = "Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue, "
            + "combinado pra {data}. Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊";

    @Test
    void modeloPadrao() {
        String texto = MensagemCobranca.montar(MODELO_PADRAO, "Maria Aparecida", new BigDecimal("85"),
                LocalDate.of(2026, 11, 18), "acougue@pix.com", null);

        assertThat(texto).isEqualTo("Oi, Maria! Tudo bem? Passando pra lembrar do valor de R$ 85,00 do açougue, "
                + "combinado pra 18/11. Se preferir, pode pagar no Pix: acougue@pix.com. Obrigada! 😊");
    }

    @Test
    void semPixRemoveFrase() {
        String texto = MensagemCobranca.montar(MODELO_PADRAO, "Maria", new BigDecimal("1230"),
                LocalDate.of(2026, 11, 18), "  ", null);

        assertThat(texto).doesNotContain("Pix").doesNotContain("{pix}");
        assertThat(texto).isEqualTo("Oi, Maria! Tudo bem? Passando pra lembrar do valor de R$ 1.230,00 do açougue, "
                + "combinado pra 18/11. Obrigada! 😊");
    }

    @Test
    void trocaLinkDoExtrato() {
        String texto = MensagemCobranca.montar("Veja seu extrato: {link_extrato}", "Maria", BigDecimal.TEN,
                LocalDate.of(2026, 11, 18), null, "https://caderninho.app/e/abc");

        assertThat(texto).isEqualTo("Veja seu extrato: https://caderninho.app/e/abc");
    }

    @Test
    void linkCodificado() {
        String link = MensagemCobranca.linkWhatsApp("5511987654321", "Oi, Maria! Valor de R$ 85,00 😊");

        assertThat(link).startsWith("https://wa.me/5511987654321?text=");
        assertThat(link).contains("%20").contains("R%24").doesNotContain(" ").doesNotContain("+");
    }
}
