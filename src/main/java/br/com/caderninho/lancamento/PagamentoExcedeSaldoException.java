package br.com.caderninho.lancamento;

import java.math.BigDecimal;

/** O pagamento é maior do que o cliente deve: a tela pede confirmação antes de registrar. */
public class PagamentoExcedeSaldoException extends RuntimeException {

    private final BigDecimal saldoAtual;

    public PagamentoExcedeSaldoException(BigDecimal saldoAtual) {
        super("Pagamento maior que o saldo do cliente (" + saldoAtual + ")");
        this.saldoAtual = saldoAtual;
    }

    public BigDecimal getSaldoAtual() {
        return saldoAtual;
    }
}
