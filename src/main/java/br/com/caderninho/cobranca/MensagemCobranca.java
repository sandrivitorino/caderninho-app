package br.com.caderninho.cobranca;

import br.com.caderninho.comum.Dinheiro;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.saldo.VendaEmAberto;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Monta a mensagem de cobrança a partir do modelo das Configurações, e o link do WhatsApp. */
public final class MensagemCobranca {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final String PIX = "{pix}";

    private MensagemCobranca() {
    }

    /**
     * Troca as variáveis do modelo: {nome} (só o primeiro nome), {valor} ("1.230,00"),
     * {data} ("18/11"), {pix}, {link_extrato} e {itens} (a lista do que está sendo cobrado).
     * Sem chave Pix, a frase inteira que fala do Pix sai da mensagem.
     */
    public static String montar(String modelo, String nome, BigDecimal valor, LocalDate data, String pix,
                                String linkExtrato, String itens) {
        return montar(modelo, nome, valor, data, pix, linkExtrato, itens, null, null);
    }

    /**
     * Igual ao anterior, para a mensagem de quem já pagou uma parte:
     * também troca {pago} ("150,00") e {data_pagamento} ("23/11") pelo último pagamento.
     */
    public static String montar(String modelo, String nome, BigDecimal valor, LocalDate data, String pix,
                                String linkExtrato, String itens, BigDecimal pago, LocalDate dataPagamento) {
        String texto = modelo
                .replace("{pago}", pago == null ? "" : Dinheiro.numero(pago))
                .replace("{data_pagamento}", dataPagamento == null ? "" : DIA_MES.format(dataPagamento));
        boolean semPix = pix == null || pix.isBlank();
        if (semPix) {
            texto = removerFraseComPix(texto);
        }
        return texto
                .replace("{nome}", primeiroNome(nome))
                .replace("{valor}", valor == null ? "" : Dinheiro.numero(valor))
                .replace("{data}", data == null ? "" : DIA_MES.format(data))
                .replace(PIX, semPix ? "" : pix.trim())
                .replace("{link_extrato}", linkExtrato == null ? "" : linkExtrato)
                .replace("{itens}", itens == null ? "" : itens);
    }

    /**
     * Uma linha por compra em aberto, na ordem em que os pagamentos as quitam:
     * "• 05/11 picanha 1,5kg (vence hoje): R$ 130,00 (de R$ 180,00)" ou "• Do caderno (venceu 10/11): R$ 320,00".
     */
    public static String listarItens(List<VendaEmAberto> emAberto, Map<Long, VendaFiado> vendasPorId, LocalDate hoje) {
        StringBuilder texto = new StringBuilder();
        for (VendaEmAberto item : emAberto) {
            VendaFiado venda = vendasPorId.get(item.vendaId());
            if (texto.length() > 0) {
                texto.append('\n');
            }
            texto.append("• ");
            if (!venda.isDoCaderno()) {
                texto.append(DIA_MES.format(venda.getDataCompra())).append(' ');
            }
            texto.append(venda.tituloParaCliente("Compra"))
                    .append(" (").append(situacao(item.dataCobranca(), hoje)).append("): ")
                    .append(Dinheiro.formatar(item.restante()));
            if (item.restante().compareTo(venda.getValor()) < 0) {
                texto.append(" (de ").append(Dinheiro.formatar(venda.getValor())).append(')');
            }
        }
        return texto.toString();
    }

    /**
     * Lista da mensagem de quem já pagou uma parte:
     * "• picanha 1,5kg: faltam R$ 30,00 de R$ 180,00 (pra 30/11)" ou "• linguiça toscana: R$ 64,90 (pra 05/12)".
     */
    public static String listarItensParcial(List<VendaEmAberto> emAberto, Map<Long, VendaFiado> vendasPorId) {
        StringBuilder texto = new StringBuilder();
        for (VendaEmAberto item : emAberto) {
            VendaFiado venda = vendasPorId.get(item.vendaId());
            if (texto.length() > 0) {
                texto.append('\n');
            }
            texto.append("• ").append(venda.tituloParaCliente("Compra")).append(": ");
            if (item.restante().compareTo(venda.getValor()) < 0) {
                texto.append("faltam ").append(Dinheiro.formatar(item.restante()))
                        .append(" de ").append(Dinheiro.formatar(venda.getValor()));
            } else {
                texto.append(Dinheiro.formatar(item.restante()));
            }
            texto.append(" (pra ").append(DIA_MES.format(item.dataCobranca())).append(')');
        }
        return texto.toString();
    }

    /** "venceu 10/11", "vence hoje" ou "vence 05/12". */
    private static String situacao(LocalDate cobranca, LocalDate hoje) {
        if (cobranca.isBefore(hoje)) {
            return "venceu " + DIA_MES.format(cobranca);
        }
        return cobranca.isEqual(hoje) ? "vence hoje" : "vence " + DIA_MES.format(cobranca);
    }

    /** https://wa.me/5511987654321?text=Oi%2C%20Maria... (espaços como %20, não "+"). */
    public static String linkWhatsApp(String numero, String texto) {
        return "https://wa.me/" + numero + "?text=" + codificar(texto);
    }

    /**
     * Link que abre a conversa direto no aplicativo do WhatsApp, conforme o aparelho:
     * no celular, o wa.me aberto pelo navegador mostra uma página com o botão "Abrir app".
     * - Android: link "intent" do esquema whatsapp (sem fixar o pacote, então serve para o WhatsApp
     *   comum e o Business); se não houver WhatsApp instalado, cai no wa.me.
     * - iPhone/iPad: esquema whatsapp://.
     * - Computador (ou aparelho desconhecido): wa.me, que oferece o WhatsApp Web.
     */
    public static String linkWhatsApp(String numero, String texto, String userAgent) {
        String ua = userAgent == null ? "" : userAgent;
        if (ua.contains("Android")) {
            return "intent://send/?phone=" + numero + "&text=" + codificar(texto)
                    + "#Intent;scheme=whatsapp;S.browser_fallback_url=" + codificar(linkWhatsApp(numero, texto)) + ";end";
        }
        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iPod")) {
            return "whatsapp://send?phone=" + numero + "&text=" + codificar(texto);
        }
        return linkWhatsApp(numero, texto);
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String primeiroNome(String nome) {
        if (nome == null || nome.isBlank()) {
            return "";
        }
        return nome.trim().split("\\s+")[0];
    }

    /**
     * Remove do início da frase (depois do último . ! ? ou quebra de linha) até o ponto final que vem depois de {pix}.
     * A quebra de linha conta como início de frase para não apagar a lista de itens que vem antes.
     */
    private static String removerFraseComPix(String texto) {
        int posicao = texto.indexOf(PIX);
        if (posicao < 0) {
            return texto;
        }
        int inicio = 0;
        for (int i = posicao - 1; i >= 0; i--) {
            char c = texto.charAt(i);
            if (c == '.' || c == '!' || c == '?' || c == '\n') {
                inicio = i + 1;
                break;
            }
        }
        int pontoFinal = texto.indexOf('.', posicao + PIX.length());
        int fim = pontoFinal < 0 ? texto.length() : pontoFinal + 1;
        // Se a frase do Pix ocupava a linha inteira, tira a quebra de linha também (sem deixar linha em branco).
        boolean linhaInteira = (inicio == 0 || texto.charAt(inicio - 1) == '\n')
                && fim < texto.length() && texto.charAt(fim) == '\n';
        if (linhaInteira) {
            fim++;
        }
        String resultado = texto.substring(0, inicio) + texto.substring(fim);
        return resultado.replaceAll(" {2,}", " ").replaceAll("\n +", "\n").trim();
    }
}
