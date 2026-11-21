package br.com.caderninho.notificacao;

import br.com.caderninho.comum.Dinheiro;
import br.com.caderninho.saldo.ResumoCliente;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/**
 * Decide QUAIS notificações mandar hoje (classe pura, sem Spring):
 * - diária: só o que vence HOJE;
 * - semanal (segunda-feira): resumo de quem está atrasado.
 * Atrasado não gera aviso todo dia, para não virar incômodo.
 */
public final class PlanejadorNotificacoes {

    private static final String TITULO = "Açougue";
    private static final String URL = "/";

    private PlanejadorNotificacoes() {
    }

    public static List<Notificacao> planejar(Collection<ResumoCliente> resumos, LocalDate hoje) {
        List<Notificacao> notificacoes = new ArrayList<>();

        List<BigDecimal> venceHoje = valoresPositivos(resumos, ResumoCliente::valorVenceHoje);
        if (!venceHoje.isEmpty()) {
            int n = venceHoje.size();
            String corpo = n == 1
                    ? "🔔 1 cobrança vence hoje (" + total(venceHoje) + ")"
                    : "🔔 " + n + " cobranças vencem hoje (" + total(venceHoje) + ")";
            notificacoes.add(new Notificacao(Notificacao.DIARIA, TITULO, corpo, URL));
        }

        if (hoje.getDayOfWeek() == DayOfWeek.MONDAY) {
            List<BigDecimal> atrasados = valoresPositivos(resumos, ResumoCliente::valorAtrasado);
            if (!atrasados.isEmpty()) {
                int n = atrasados.size();
                String corpo = n == 1
                        ? "⏰ 1 cliente em atraso (" + total(atrasados) + ")"
                        : "⏰ " + n + " clientes em atraso (" + total(atrasados) + ")";
                notificacoes.add(new Notificacao(Notificacao.SEMANAL, TITULO, corpo, URL));
            }
        }
        return notificacoes;
    }

    /** Um valor por cliente, só dos clientes em que ele é maior que zero. */
    private static List<BigDecimal> valoresPositivos(Collection<ResumoCliente> resumos,
                                                     Function<ResumoCliente, BigDecimal> campo) {
        return resumos.stream().map(campo).filter(v -> v.signum() > 0).toList();
    }

    private static String total(List<BigDecimal> valores) {
        return Dinheiro.formatar(valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
