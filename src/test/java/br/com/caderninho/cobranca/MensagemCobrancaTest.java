package br.com.caderninho.cobranca;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.saldo.VendaEmAberto;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.Test;

class MensagemCobrancaTest {

    static final String MODELO_PADRAO = "Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue, "
            + "combinado pra {data}. Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊";

    @Test
    void modeloPadrao() {
        String texto = MensagemCobranca.montar(MODELO_PADRAO, "Maria Aparecida", new BigDecimal("85"),
                LocalDate.of(2026, 11, 18), "acougue@pix.com", null, "");

        assertThat(texto).isEqualTo("Oi, Maria! Tudo bem? Passando pra lembrar do valor de R$ 85,00 do açougue, "
                + "combinado pra 18/11. Se preferir, pode pagar no Pix: acougue@pix.com. Obrigada! 😊");
    }

    @Test
    void semPixRemoveFrase() {
        String texto = MensagemCobranca.montar(MODELO_PADRAO, "Maria", new BigDecimal("1230"),
                LocalDate.of(2026, 11, 18), "  ", null, "");

        assertThat(texto).doesNotContain("Pix").doesNotContain("{pix}");
        assertThat(texto).isEqualTo("Oi, Maria! Tudo bem? Passando pra lembrar do valor de R$ 1.230,00 do açougue, "
                + "combinado pra 18/11. Obrigada! 😊");
    }

    @Test
    void trocaLinkDoExtrato() {
        String texto = MensagemCobranca.montar("Veja seu extrato: {link_extrato}", "Maria", BigDecimal.TEN,
                LocalDate.of(2026, 11, 18), null, "https://caderninho.app/e/abc", "");

        assertThat(texto).isEqualTo("Veja seu extrato: https://caderninho.app/e/abc");
    }

    static final String MODELO_NOVO = "Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue:\n"
            + "{itens}\n"
            + "Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊";

    static final LocalDate HOJE = LocalDate.of(2026, 11, 21);

    private static LocalDate nov(int dia) {
        return LocalDate.of(2026, 11, dia);
    }

    private static VendaFiado venda(long id, String valor, LocalDate compra, LocalDate cobranca, String descricao,
                                    boolean doCaderno) {
        VendaFiado v = new VendaFiado(1L, new BigDecimal(valor), descricao, compra, cobranca, "c" + id);
        ReflectionTestUtils.setField(v, "id", id);
        if (doCaderno) {
            v.marcarDoCaderno();
        }
        return v;
    }

    private static String itens(List<VendaFiado> vendas, String... restantes) {
        List<VendaEmAberto> emAberto = new java.util.ArrayList<>();
        for (int i = 0; i < vendas.size(); i++) {
            VendaFiado v = vendas.get(i);
            emAberto.add(new VendaEmAberto(v.getId(), new BigDecimal(restantes[i]), v.getDataCobranca()));
        }
        Map<Long, VendaFiado> porId = new java.util.HashMap<>();
        vendas.forEach(v -> porId.put(v.getId(), v));
        return MensagemCobranca.listarItens(emAberto, porId, HOJE);
    }

    @Test
    void itensFormatados() {
        String texto = itens(List.of(
                venda(1, "320.00", nov(21), nov(10), null, true),
                venda(2, "60.00", nov(21), nov(12), "alcatra 2kg", true),
                venda(3, "180.00", nov(5), nov(21), "picanha 1,5kg", false),
                venda(4, "64.90", nov(19), LocalDate.of(2026, 12, 5), "linguiça toscana 2kg", false),
                venda(5, "30.00", nov(20), nov(28), null, false)),
                "320.00", "60.00", "130.00", "64.90", "30.00");

        assertThat(texto.split("\n")).containsExactly(
                "• Compra anterior (venceu 10/11): R$ 320,00",
                "• alcatra 2kg (venceu 12/11): R$ 60,00",
                "• 05/11 picanha 1,5kg (vence hoje): R$ 130,00 (de R$ 180,00)",
                "• 19/11 linguiça toscana 2kg (vence 05/12): R$ 64,90",
                "• 20/11 Compra (vence 28/11): R$ 30,00");
    }

    @Test
    void modeloPadraoNovo() {
        String lista = itens(List.of(
                venda(1, "320.00", nov(21), nov(10), null, true),
                venda(2, "64.90", nov(19), LocalDate.of(2026, 12, 5), "linguiça toscana 2kg", false)),
                "320.00", "64.90");

        String texto = MensagemCobranca.montar(MODELO_NOVO, "Marcos Oliveira", new BigDecimal("384.90"), nov(10),
                "acougue@pix.com", null, lista);

        assertThat(texto).isEqualTo("Oi, Marcos! Tudo bem? Passando pra lembrar do valor de R$ 384,90 do açougue:\n"
                + "• Compra anterior (venceu 10/11): R$ 320,00\n"
                + "• 19/11 linguiça toscana 2kg (vence 05/12): R$ 64,90\n"
                + "Se preferir, pode pagar no Pix: acougue@pix.com. Obrigada! 😊");
    }

    @Test
    void semPixNaoApagaLista() {
        String lista = itens(List.of(venda(1, "40.00", nov(15), nov(18), "2 kg. alcatra", false)), "40.00");

        String texto = MensagemCobranca.montar(MODELO_NOVO, "Ana", new BigDecimal("40"), nov(18), "", null, lista);

        assertThat(texto).isEqualTo("Oi, Ana! Tudo bem? Passando pra lembrar do valor de R$ 40,00 do açougue:\n"
                + "• 15/11 2 kg. alcatra (venceu 18/11): R$ 40,00\n"
                + "Obrigada! 😊");
    }

    static final String MODELO_PARCIAL = "Oi, {nome}! Tudo bem?\n"
            + "Recebemos parte do pagamento, R$ {pago}, no dia {data_pagamento}.\n"
            + "Ficou faltando R$ {valor} no açougue:\n"
            + "{itens}\n"
            + "Se preferir, pode pagar no Pix: {pix}.\n"
            + "Obrigada! 😊";

    private static String itensParcial(List<VendaFiado> vendas, String... restantes) {
        List<VendaEmAberto> emAberto = new java.util.ArrayList<>();
        for (int i = 0; i < vendas.size(); i++) {
            VendaFiado v = vendas.get(i);
            emAberto.add(new VendaEmAberto(v.getId(), new BigDecimal(restantes[i]), v.getDataCobranca()));
        }
        Map<Long, VendaFiado> porId = new java.util.HashMap<>();
        vendas.forEach(v -> porId.put(v.getId(), v));
        return MensagemCobranca.listarItensParcial(emAberto, porId);
    }

    @Test
    void itensDaMensagemParcial() {
        String texto = itensParcial(List.of(
                venda(1, "180.00", nov(5), nov(30), "picanha 1,5kg", false),
                venda(2, "64.90", nov(19), LocalDate.of(2026, 12, 5), "linguiça toscana", false),
                venda(3, "40.00", nov(21), nov(30), null, true)),
                "30.00", "64.90", "40.00");

        assertThat(texto.split("\n")).containsExactly(
                "• picanha 1,5kg: faltam R$ 30,00 de R$ 180,00 (pra 30/11)",
                "• linguiça toscana: R$ 64,90 (pra 05/12)",
                "• Compra anterior: R$ 40,00 (pra 30/11)");
    }

    @Test
    void mensagemParcialCompleta() {
        String itens = itensParcial(List.of(venda(1, "180.00", nov(5), nov(30), "picanha 1,5kg", false)), "30.00");

        String texto = MensagemCobranca.montar(MODELO_PARCIAL, "Ana Paula", new BigDecimal("30"), nov(30),
                "acougue@pix.com", null, itens, new BigDecimal("150"), LocalDate.of(2026, 11, 23));

        assertThat(texto).isEqualTo("Oi, Ana! Tudo bem?\n"
                + "Recebemos parte do pagamento, R$ 150,00, no dia 23/11.\n"
                + "Ficou faltando R$ 30,00 no açougue:\n"
                + "• picanha 1,5kg: faltam R$ 30,00 de R$ 180,00 (pra 30/11)\n"
                + "Se preferir, pode pagar no Pix: acougue@pix.com.\n"
                + "Obrigada! 😊");
    }

    @Test
    void mensagemParcialSemPixNaoDeixaLinhaEmBranco() {
        String itens = itensParcial(List.of(venda(1, "180.00", nov(5), nov(30), "picanha 1,5kg", false)), "30.00");

        String texto = MensagemCobranca.montar(MODELO_PARCIAL, "Ana", new BigDecimal("30"), nov(30),
                "", null, itens, new BigDecimal("150"), LocalDate.of(2026, 11, 23));

        assertThat(texto).endsWith("(pra 30/11)\nObrigada! 😊").doesNotContain("\n\n");
    }

    static final String ANDROID = "Mozilla/5.0 (Linux; Android 14; SM-A145M) AppleWebKit/537.36 (KHTML, like Gecko) "
            + "Chrome/131.0.0.0 Mobile Safari/537.36";
    static final String IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 "
            + "(KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1";
    static final String COMPUTADOR = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
            + "Chrome/131.0.0.0 Safari/537.36";

    @Test
    void androidAbreDiretoNoAppComPaginaDeReserva() {
        String link = MensagemCobranca.linkWhatsApp("5511987654321", "Oi, Maria! R$ 85,00 #1", ANDROID);

        // Sem "package": abre o WhatsApp comum ou o Business, o que estiver instalado.
        assertThat(link).startsWith("intent://send/?phone=5511987654321&text=Oi%2C%20Maria%21%20R%24%2085%2C00%20%231"
                + "#Intent;scheme=whatsapp;S.browser_fallback_url=https%3A%2F%2Fwa.me%2F5511987654321")
                .endsWith(";end")
                .doesNotContain("package=");
    }

    @Test
    void iphoneAbreDiretoNoApp() {
        assertThat(MensagemCobranca.linkWhatsApp("5511987654321", "Oi, Maria!", IPHONE))
                .isEqualTo("whatsapp://send?phone=5511987654321&text=Oi%2C%20Maria%21");
    }

    @Test
    void computadorContinuaComWaMe() {
        assertThat(MensagemCobranca.linkWhatsApp("5511987654321", "Oi", COMPUTADOR))
                .isEqualTo("https://wa.me/5511987654321?text=Oi");
        assertThat(MensagemCobranca.linkWhatsApp("5511987654321", "Oi", null))
                .isEqualTo("https://wa.me/5511987654321?text=Oi");
    }

    @Test
    void linkCodificado() {
        String link = MensagemCobranca.linkWhatsApp("5511987654321", "Oi, Maria! Valor de R$ 85,00 😊");

        assertThat(link).startsWith("https://wa.me/5511987654321?text=");
        assertThat(link).contains("%20").contains("R%24").doesNotContain(" ").doesNotContain("+");
    }
}
