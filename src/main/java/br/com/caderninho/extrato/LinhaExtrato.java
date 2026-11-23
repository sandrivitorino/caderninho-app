package br.com.caderninho.extrato;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Uma linha do extrato geral: uma venda fiado (venda = true) ou um pagamento. */
public record LinhaExtrato(
        LocalDate data,
        Long clienteId,
        String cliente,
        String descricao,
        boolean venda,
        BigDecimal valor,
        Instant criadoEm) {
}
