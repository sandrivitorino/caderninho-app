package br.com.caderninho.painel;

import java.math.BigDecimal;
import java.util.List;

/** Tudo o que a tela "Hoje" mostra. */
public record Painel(BigDecimal dinheiroNaRua, BigDecimal recebidoNoMes, List<LinhaVencido> vencidos,
                     List<LinhaDepois> vaoPagarDepois) {
}
