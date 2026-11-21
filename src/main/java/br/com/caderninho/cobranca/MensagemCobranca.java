package br.com.caderninho.cobranca;

import br.com.caderninho.comum.Dinheiro;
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
     * {data} ("18/11"), {pix} e {link_extrato}.
     * Sem chave Pix, a frase inteira que fala do Pix sai da mensagem.
     */
    public static String montar(String modelo, String nome, BigDecimal valor, LocalDate data, String pix,
                                String linkExtrato) {
        String texto = modelo;
        boolean semPix = pix == null || pix.isBlank();
        if (semPix) {
            texto = removerFraseComPix(texto);
        }
        return texto
                .replace("{nome}", primeiroNome(nome))
                .replace("{valor}", valor == null ? "" : Dinheiro.numero(valor))
                .replace("{data}", data == null ? "" : DIA_MES.format(data))
                .replace(PIX, semPix ? "" : pix.trim())
                .replace("{link_extrato}", linkExtrato == null ? "" : linkExtrato);
    }

    /** https://wa.me/5511987654321?text=Oi%2C%20Maria... (espaços como %20, não "+"). */
    public static String linkWhatsApp(String numero, String texto) {
        String codificado = URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + numero + "?text=" + codificado;
    }

    private static String primeiroNome(String nome) {
        if (nome == null || nome.isBlank()) {
            return "";
        }
        return nome.trim().split("\\s+")[0];
    }

    /** Remove do início da frase (depois do último . ! ou ?) até o ponto final que vem depois de {pix}. */
    private static String removerFraseComPix(String texto) {
        int posicao = texto.indexOf(PIX);
        if (posicao < 0) {
            return texto;
        }
        int inicio = 0;
        for (int i = posicao - 1; i >= 0; i--) {
            char c = texto.charAt(i);
            if (c == '.' || c == '!' || c == '?') {
                inicio = i + 1;
                break;
            }
        }
        int pontoFinal = texto.indexOf('.', posicao + PIX.length());
        int fim = pontoFinal < 0 ? texto.length() : pontoFinal + 1;
        String resultado = texto.substring(0, inicio) + texto.substring(fim);
        return resultado.replaceAll(" {2,}", " ").trim();
    }
}
