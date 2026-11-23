package br.com.caderninho.painel;

import java.math.BigDecimal;
import java.time.Instant;

/** Um cliente na lista de vencidos da tela "Hoje". diasAtraso = 0 quer dizer "vence hoje". */
public record LinhaVencido(
        Long clienteId,
        String nome,
        BigDecimal valorVencido,
        long diasAtraso,
        boolean podeCobrar,
        Instant cobradoEm,
        boolean combinouHoje) {
}
