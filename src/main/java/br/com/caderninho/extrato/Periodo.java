package br.com.caderninho.extrato;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Os períodos do extrato geral. A semana começa na segunda-feira. */
public enum Periodo {
    HOJE("hoje", "Hoje"),
    SEMANA("semana", "Esta semana"),
    MES("mes", "Este mês"),
    MES_PASSADO("mes-passado", "Mês passado");

    private final String parametro;
    private final String rotulo;

    Periodo(String parametro, String rotulo) {
        this.parametro = parametro;
        this.rotulo = rotulo;
    }

    /** Valor usado no endereço: /extrato?periodo=mes-passado. */
    public String parametro() {
        return parametro;
    }

    /** Texto do botão: "Este mês". */
    public String rotulo() {
        return rotulo;
    }

    public LocalDate inicio(LocalDate hoje) {
        return switch (this) {
            case HOJE -> hoje;
            case SEMANA -> hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MES -> hoje.withDayOfMonth(1);
            case MES_PASSADO -> hoje.minusMonths(1).withDayOfMonth(1);
        };
    }

    public LocalDate fim(LocalDate hoje) {
        return this == MES_PASSADO ? hoje.withDayOfMonth(1).minusDays(1) : hoje;
    }

    /** Lê o parâmetro da tela; vazio ou desconhecido vira "Hoje". */
    public static Periodo doParametro(String valor) {
        for (Periodo p : values()) {
            if (p.parametro.equals(valor)) {
                return p;
            }
        }
        return HOJE;
    }
}
