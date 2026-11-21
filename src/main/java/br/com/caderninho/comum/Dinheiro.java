package br.com.caderninho.comum;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Mostra valores em reais no formato brasileiro: "R$ 1.230,00". */
public final class Dinheiro {

    private static final Locale BRASIL = Locale.of("pt", "BR");

    private Dinheiro() {
    }

    /** "R$ 1.230,00". */
    public static String formatar(BigDecimal valor) {
        // NumberFormat não é seguro para várias threads ao mesmo tempo, então criamos um por chamada.
        String texto = NumberFormat.getCurrencyInstance(BRASIL).format(valor);
        // O Java usa um espaço "não separável" depois do R$; trocamos por espaço comum.
        return texto.replace(' ', ' ').replace(' ', ' ');
    }

    /** "1.230,00" (sem o "R$"). */
    public static String numero(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(BRASIL);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        return formato.format(valor);
    }
}
