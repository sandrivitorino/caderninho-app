package br.com.caderninho.comum;

import java.math.BigDecimal;

/**
 * Entende o valor do jeito que a gente digita no Brasil:
 * "85", "85,5", "85,50", "1.230,00", "R$ 85,00" e também "85.5".
 */
public final class ValorParser {

    // Com vírgula: "1.230,00" (pontos de milhar) ou "1230,5".
    private static final String COM_VIRGULA = "\\d{1,3}(\\.\\d{3})+,\\d{1,2}|\\d+,\\d{1,2}";
    // Só pontos de milhar, sem centavos: "1.230" ou "12.345.678".
    private static final String SO_MILHAR = "\\d{1,3}(\\.\\d{3})+";
    // Inteiro ou com ponto decimal: "85" ou "85.5".
    private static final String COM_PONTO = "\\d+(\\.\\d{1,2})?";

    private ValorParser() {
    }

    /** Devolve o valor com 2 casas decimais, ou lança IllegalArgumentException("Valor inválido"). */
    public static BigDecimal parse(String texto) {
        if (texto == null) {
            throw invalido();
        }
        String limpo = texto.replace("R$", "").replaceAll("[\\s\\u00A0]", "");

        String numero;
        if (limpo.matches(COM_VIRGULA)) {
            numero = limpo.replace(".", "").replace(",", ".");
        } else if (limpo.matches(SO_MILHAR)) {
            numero = limpo.replace(".", "");
        } else if (limpo.matches(COM_PONTO)) {
            numero = limpo;
        } else {
            throw invalido();
        }

        BigDecimal valor = new BigDecimal(numero).setScale(2);
        if (valor.signum() <= 0) {
            throw invalido();
        }
        return valor;
    }

    private static IllegalArgumentException invalido() {
        return new IllegalArgumentException("Valor inválido");
    }
}
