package br.com.caderninho.cobranca;

import java.util.Optional;

/**
 * Regra do número de WhatsApp: só celular brasileiro, (DDD) 9XXXX-XXXX.
 * Aceita o número colado do WhatsApp ("+55 73 98123-5678") e o formato antigo sem o 9 ("(73) 8123-5678").
 * Se não der para ter certeza do número, devolve vazio: melhor recusar
 * do que abrir conversa com a pessoa errada.
 */
public final class TelefoneWhatsApp {

    private TelefoneWhatsApp() {
    }

    /** "(73) 98123-5678", para gravar e mostrar. */
    public static Optional<String> formatar(String telefone) {
        return onzeDigitos(telefone).map(d -> "(" + d.substring(0, 2) + ") " + d.substring(2, 7) + "-" + d.substring(7));
    }

    /** "5573981235678", para o link do WhatsApp (55 = Brasil). */
    public static Optional<String> normalizar(String telefone) {
        return onzeDigitos(telefone).map(d -> "55" + d);
    }

    /** DDD + 9 + 8 números, ou vazio se não for um celular válido. */
    private static Optional<String> onzeDigitos(String telefone) {
        if (telefone == null) {
            return Optional.empty();
        }
        String d = telefone.replaceAll("\\D", "");
        // Veio com o 55 do Brasil na frente (ex.: colado do WhatsApp).
        if ((d.length() == 12 || d.length() == 13) && d.startsWith("55")) {
            d = d.substring(2);
        }
        // Celular antigo, de antes do 9 na frente (ex.: (73) 8123-5678): celulares começavam com 6, 7, 8 ou 9.
        if (d.length() == 10 && d.charAt(2) >= '6') {
            d = d.substring(0, 2) + "9" + d.substring(2);
        }
        boolean dddValido = d.length() == 11 && d.charAt(0) != '0' && d.charAt(1) != '0';
        return dddValido && d.charAt(2) == '9' ? Optional.of(d) : Optional.empty();
    }
}
