package br.com.caderninho.extrato;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Gera o código secreto do link público de extrato de cada cliente.
 * 32 bytes aleatórios (256 bits) tornam impossível adivinhar o link de outra pessoa.
 */
public final class TokenExtrato {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private TokenExtrato() {
    }

    /** Um token novo, com 43 caracteres seguros para URL (A-Z, a-z, 0-9, "-" e "_"). */
    public static String novo() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
