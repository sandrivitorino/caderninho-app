package br.com.caderninho.cobranca;

import java.util.Optional;

/**
 * Transforma o telefone digitado no número que o link do WhatsApp espera: 55 + DDD + número.
 * "(11) 98765-4321", "11987654321" e "+55 11 98765-4321" viram "5511987654321".
 * Se não der para ter certeza do número, devolve vazio: melhor desabilitar o "Cobrar"
 * do que abrir conversa com a pessoa errada.
 */
public final class TelefoneWhatsApp {

    private TelefoneWhatsApp() {
    }

    public static Optional<String> normalizar(String telefone) {
        if (telefone == null) {
            return Optional.empty();
        }
        String digitos = telefone.replaceAll("\\D", "");
        // DDD + número (fixo tem 10 dígitos, celular 11): falta só o código do Brasil.
        if (digitos.length() == 10 || digitos.length() == 11) {
            return Optional.of("55" + digitos);
        }
        // Já veio com o 55 do Brasil.
        if ((digitos.length() == 12 || digitos.length() == 13) && digitos.startsWith("55")) {
            return Optional.of(digitos);
        }
        return Optional.empty();
    }
}
