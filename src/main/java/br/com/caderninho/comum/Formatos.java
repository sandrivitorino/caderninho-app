package br.com.caderninho.comum;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Formatação para as telas. Nos templates Thymeleaf use {@code ${@fmt.dinheiro(valor)}}.
 * (É um bean do Spring porque o Thymeleaf não deixa chamar métodos estáticos nos templates.)
 */
@Component("fmt")
public class Formatos {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale BRASIL = Locale.of("pt", "BR");

    private final Clock relogio;

    public Formatos(Clock relogio) {
        this.relogio = relogio;
    }

    /** "R$ 1.230,00". */
    public String dinheiro(BigDecimal valor) {
        return valor == null ? "" : Dinheiro.formatar(valor);
    }

    /** "1.230,00" (para preencher campos de formulário). */
    public String numero(BigDecimal valor) {
        return valor == null ? "" : Dinheiro.numero(valor);
    }

    /** "20/11/2026". */
    public String data(LocalDate data) {
        return data == null ? "" : DATA.format(data);
    }

    /** "20/11". */
    public String diaMes(LocalDate data) {
        return data == null ? "" : DIA_MES.format(data);
    }

    /** "Sexta, 20/11". */
    public String diaSemana(LocalDate data) {
        if (data == null) {
            return "";
        }
        String nome = data.getDayOfWeek().getDisplayName(TextStyle.FULL, BRASIL).split("-")[0];
        return Character.toUpperCase(nome.charAt(0)) + nome.substring(1) + ", " + DIA_MES.format(data);
    }

    /** "20/11" de um instante, no fuso de Brasília. */
    public String diaMes(Instant instante) {
        return instante == null ? "" : DIA_MES.format(instante.atZone(relogio.getZone()));
    }
}
