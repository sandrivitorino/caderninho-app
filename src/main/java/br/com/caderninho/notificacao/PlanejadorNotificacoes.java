package br.com.caderninho.notificacao;

import br.com.caderninho.comum.Dinheiro;
import java.math.BigDecimal;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Monta o aviso "vence hoje" com os nomes (classe pura, sem Spring).
 * Só entra quem ainda deve algo que vence hoje; quem pagou tudo fica de fora.
 */
public final class PlanejadorNotificacoes {

    /** Quantos nomes cabem no aviso; o resto vira "+ N outros". */
    static final int MAXIMO_DE_NOMES = 3;

    private static final String TITULO = "Açougue";
    private static final String URL = "/";

    /** Ordem alfabética do português: acento não joga o nome para o fim da lista. */
    private static final Collator ALFABETICA = Collator.getInstance(Locale.of("pt", "BR"));

    /** Um cliente e o que ele ainda deve do que vence hoje. */
    public record Devedor(String nome, BigDecimal valor) {
    }

    private PlanejadorNotificacoes() {
    }

    public static Optional<Notificacao> venceHoje(List<Devedor> devedores, String tipo) {
        List<Devedor> lista = devedores.stream()
                .filter(d -> d.valor().signum() > 0)
                .sorted(Comparator.comparing(Devedor::nome, ALFABETICA))
                .toList();
        if (lista.isEmpty()) {
            return Optional.empty();
        }

        StringBuilder corpo = new StringBuilder(lista.size() == 1 ? "🔔 Vence hoje: " : "🔔 Vencem hoje: ");
        List<Devedor> mostrados = lista.subList(0, Math.min(MAXIMO_DE_NOMES, lista.size()));
        for (int i = 0; i < mostrados.size(); i++) {
            Devedor d = mostrados.get(i);
            corpo.append(i == 0 ? "" : ", ").append(d.nome()).append(" (").append(Dinheiro.formatar(d.valor())).append(')');
        }
        int outros = lista.size() - mostrados.size();
        if (outros > 0) {
            BigDecimal total = lista.stream().map(Devedor::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
            corpo.append(", + ").append(outros).append(outros == 1 ? " outro" : " outros")
                    .append(" (total ").append(Dinheiro.formatar(total)).append(')');
        }
        return Optional.of(new Notificacao(tipo, TITULO, corpo.toString(), URL));
    }
}
