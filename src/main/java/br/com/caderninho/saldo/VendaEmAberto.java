package br.com.caderninho.saldo;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Uma venda que ainda não foi totalmente paga, com quanto falta pagar dela. */
public record VendaEmAberto(Long vendaId, BigDecimal restante, LocalDate dataCobranca) {
}
