package br.com.caderninho.saldo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A situação de um cliente num dia.
 *
 * @param saldo                vendas − pagamentos (negativo = cliente tem crédito)
 * @param valorVencido         valorVenceHoje + valorAtrasado
 * @param valorVenceHoje       o que falta pagar das vendas com cobrança hoje
 * @param valorAtrasado        o que falta pagar das vendas com cobrança antes de hoje
 * @param vencimentoMaisAntigo menor data de cobrança entre as vendas em aberto (ou null)
 * @param emAberto             vendas ainda não quitadas
 */
public record ResumoCliente(
        BigDecimal saldo,
        BigDecimal valorVencido,
        BigDecimal valorVenceHoje,
        BigDecimal valorAtrasado,
        LocalDate vencimentoMaisAntigo,
        List<VendaEmAberto> emAberto) {
}
