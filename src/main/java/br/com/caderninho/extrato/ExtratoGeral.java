package br.com.caderninho.extrato;

import br.com.caderninho.lancamento.FormaPagamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * O extrato geral do açougue num período.
 *
 * @param vendido          soma das vendas fiado do período (sem a dívida trazida do caderno)
 * @param recebido         soma dos pagamentos do período
 * @param recebidoPorForma recebido dividido por Dinheiro / Pix / Outro (só as formas que aparecem)
 * @param dias             lançamentos agrupados por dia, do mais recente para o mais antigo
 */
public record ExtratoGeral(
        Periodo periodo,
        LocalDate inicio,
        LocalDate fim,
        BigDecimal vendido,
        BigDecimal recebido,
        Map<FormaPagamento, BigDecimal> recebidoPorForma,
        Map<LocalDate, List<LinhaExtrato>> dias) {
}
