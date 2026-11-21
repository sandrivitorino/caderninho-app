package br.com.caderninho.saldo;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CalculadoraSaldoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 20);

    private static VendaFiado venda(long id, String valor, LocalDate compra, LocalDate cobranca) {
        VendaFiado v = new VendaFiado(1L, new BigDecimal(valor), null, compra, cobranca, "chave-" + id);
        ReflectionTestUtils.setField(v, "id", id); // o id normalmente vem do banco
        return v;
    }

    private static Pagamento pagamento(String valor) {
        return new Pagamento(1L, new BigDecimal(valor), HOJE, FormaPagamento.DINHEIRO, "p-" + valor);
    }

    private static LocalDate nov(int dia) {
        return LocalDate.of(2026, 11, dia);
    }

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void semPagamentos() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(1, "100.00", nov(1), nov(18)), venda(2, "50.00", nov(5), nov(25))), List.of(), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("150.00"));
        assertThat(r.valorAtrasado()).isEqualTo(reais("100.00"));
        assertThat(r.valorVenceHoje()).isEqualTo(reais("0.00"));
        assertThat(r.valorVencido()).isEqualTo(reais("100.00"));
        assertThat(r.vencimentoMaisAntigo()).isEqualTo(nov(18));
    }

    @Test
    void pagamentoParcialQuitaMaisAntigaPrimeiro() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(1, "100.00", nov(1), nov(18)), venda(2, "50.00", nov(5), nov(25))),
                List.of(pagamento("120.00")), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("30.00"));
        assertThat(r.emAberto()).containsExactly(new VendaEmAberto(2L, reais("30.00"), nov(25)));
        assertThat(r.valorVencido()).isEqualTo(reais("0.00"));
        assertThat(r.vencimentoMaisAntigo()).isEqualTo(nov(25));
    }

    @Test
    void pagamentoParcialDeixaRestanteVencido() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(1, "200.00", nov(1), nov(15))), List.of(pagamento("100.00")), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("100.00"));
        assertThat(r.valorAtrasado()).isEqualTo(reais("100.00"));
        assertThat(r.valorVencido()).isEqualTo(reais("100.00"));
    }

    @Test
    void venceHojeContaComoVencido() {
        ResumoCliente r = CalculadoraSaldo.calcular(List.of(venda(1, "80.00", nov(10), nov(20))), List.of(), HOJE);

        assertThat(r.valorVenceHoje()).isEqualTo(reais("80.00"));
        assertThat(r.valorAtrasado()).isEqualTo(reais("0.00"));
        assertThat(r.valorVencido()).isEqualTo(reais("80.00"));
    }

    @Test
    void pagamentoMaiorGeraCredito() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(1, "50.00", nov(1), nov(10))), List.of(pagamento("70.00")), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("-20.00"));
        assertThat(r.emAberto()).isEmpty();
        assertThat(r.valorVencido()).isEqualTo(reais("0.00"));
        assertThat(r.vencimentoMaisAntigo()).isNull();
    }

    @Test
    void creditoAbateNovaCompra() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(3, "30.00", nov(10), nov(30)), venda(1, "50.00", nov(1), nov(10))),
                List.of(pagamento("70.00")), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("10.00"));
        assertThat(r.emAberto()).containsExactly(new VendaEmAberto(3L, reais("10.00"), nov(30)));
    }

    @Test
    void mesmaDataDeCompraDesempataPeloId() {
        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(9, "40.00", nov(1), nov(30)), venda(4, "40.00", nov(1), nov(10))),
                List.of(pagamento("40.00")), HOJE);

        assertThat(r.emAberto()).containsExactly(new VendaEmAberto(9L, reais("40.00"), nov(30)));
    }

    @Test
    void dividaDoCadernoQuitadaPrimeiro() {
        VendaFiado doCaderno = venda(2, "320.00", nov(21), nov(10));
        doCaderno.marcarDoCaderno();

        ResumoCliente r = CalculadoraSaldo.calcular(
                List.of(venda(1, "60.00", nov(15), nov(20)), doCaderno), List.of(pagamento("60.00")), HOJE);

        // Mesmo com data de compra mais nova (dia do cadastro), a dívida do caderno é a mais antiga.
        assertThat(r.emAberto()).containsExactly(
                new VendaEmAberto(2L, reais("260.00"), nov(10)),
                new VendaEmAberto(1L, reais("60.00"), nov(20)));
    }

    @Test
    void semNadaTudoZero() {
        ResumoCliente r = CalculadoraSaldo.calcular(List.of(), List.of(), HOJE);

        assertThat(r.saldo()).isEqualTo(reais("0.00"));
        assertThat(r.valorVencido()).isEqualTo(reais("0.00"));
        assertThat(r.emAberto()).isEmpty();
    }
}
