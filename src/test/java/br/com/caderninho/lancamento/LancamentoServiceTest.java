package br.com.caderninho.lancamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.historico.HistoricoAlteracao;
import br.com.caderninho.historico.HistoricoRepository;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Transactional
@WithMockUser("mae")
class LancamentoServiceTest {

    private static final LocalDate COMPRA = LocalDate.of(2026, 11, 10);
    private static final LocalDate COBRANCA = LocalDate.of(2026, 11, 17);

    @Autowired LancamentoService lancamentos;
    @Autowired ClienteService clientes;
    @Autowired SaldoService saldos;
    @Autowired VendaFiadoRepository vendas;
    @Autowired HistoricoRepository historico;
    @Autowired java.time.Clock relogio;

    Cliente maria;

    @BeforeEach
    void criarCliente() {
        maria = clientes.criar("Maria", "11987654321", null);
    }

    private static String chave() {
        return UUID.randomUUID().toString();
    }

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }

    private VendaFiado vender(String valor) {
        return lancamentos.registrarVenda(maria.getId(), reais(valor), COMPRA, COBRANCA, null, chave());
    }

    private BigDecimal saldo() {
        return saldos.resumo(maria.getId()).saldo();
    }

    @Test
    void reenvioComMesmaChaveNaoDuplica() {
        String chave = chave();
        VendaFiado primeira = lancamentos.registrarVenda(maria.getId(), reais("85.50"), COMPRA, COBRANCA, null, chave);
        VendaFiado segunda = lancamentos.registrarVenda(maria.getId(), reais("85.50"), COMPRA, COBRANCA, null, chave);

        assertThat(vendas.findByClienteIdAndExcluidoEmIsNull(maria.getId())).hasSize(1);
        assertThat(segunda.getId()).isEqualTo(primeira.getId());
    }

    @Test
    void registrarDividaCaderno() {
        String chave = chave();
        VendaFiado divida = lancamentos.registrarDividaCaderno(maria.getId(), reais("320"), COBRANCA, " carnes de outubro ", chave);
        lancamentos.registrarDividaCaderno(maria.getId(), reais("320"), COBRANCA, " carnes de outubro ", chave);

        assertThat(divida.isDoCaderno()).isTrue();
        assertThat(divida.getDataCompra()).isEqualTo(LocalDate.now(relogio));
        assertThat(divida.getDescricao()).isEqualTo("carnes de outubro");
        assertThat(divida.getDataCobranca()).isEqualTo(COBRANCA);
        assertThat(vendas.findByClienteIdAndExcluidoEmIsNull(maria.getId())).hasSize(1);
        assertThat(saldo()).isEqualTo(reais("320.00"));
    }

    @Test
    void vendaSemDataCobrancaFalha() {
        assertThatThrownBy(() -> lancamentos.registrarVenda(maria.getId(), reais("10"), COMPRA, null, null, chave()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void vendaGuardaDescricaoEValorComCentavos() {
        VendaFiado venda = lancamentos.registrarVenda(maria.getId(), reais("85.5"), COMPRA, COBRANCA, " 2kg alcatra ", chave());

        assertThat(venda.getValor()).isEqualTo(reais("85.50"));
        assertThat(venda.getDescricao()).isEqualTo("2kg alcatra");
        assertThat(saldo()).isEqualTo(reais("85.50"));
    }

    @Test
    void pagamentoMaiorQueSaldoPedeConfirmacao() {
        vender("50.00");

        assertThatThrownBy(() -> lancamentos.registrarPagamento(
                maria.getId(), reais("70.00"), COBRANCA, FormaPagamento.PIX, chave(), false))
                .isInstanceOfSatisfying(PagamentoExcedeSaldoException.class,
                        e -> assertThat(e.getSaldoAtual()).isEqualTo(reais("50.00")));
        assertThat(saldo()).isEqualTo(reais("50.00"));

        lancamentos.registrarPagamento(maria.getId(), reais("70.00"), COBRANCA, FormaPagamento.PIX, chave(), true);
        assertThat(saldo()).isEqualTo(reais("-20.00"));
    }

    @Test
    void pagamentoGuardaItens() {
        VendaFiado alcatra = vender("55.00");
        VendaFiado linguica = vender("27.34");

        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), reais("27.34"), COBRANCA,
                FormaPagamento.PIX, chave(), false, java.util.Set.of(linguica.getId()));

        assertThat(lancamentos.obterPagamento(pagamento.getId()).getVendasQuitadas()).containsExactly(linguica.getId());
        assertThat(saldos.resumo(maria.getId()).emAberto()).extracting(v -> v.vendaId()).containsExactly(alcatra.getId());
        assertThat(historico.findAll().stream()
                .filter(h -> h.getEntidade().equals("Pagamento") && h.getAcao().equals("CRIOU"))
                .findFirst().orElseThrow().getDepois()).contains("vendasQuitadas");
    }

    @Test
    void itemDeOutroClienteFalha() {
        vender("50.00");
        var jose = clientes.criar("José", null, null);
        VendaFiado doJose = lancamentos.registrarVenda(jose.getId(), reais("10"), COMPRA, COBRANCA, null, chave());

        assertThatThrownBy(() -> lancamentos.registrarPagamento(maria.getId(), reais("10"), COBRANCA,
                FormaPagamento.PIX, chave(), false, java.util.Set.of(doJose.getId())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Item não é deste cliente");
    }

    @Test
    void editarPagamentoTrocaItens() {
        VendaFiado alcatra = vender("55.00");
        VendaFiado linguica = vender("27.34");
        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), reais("27.34"), COBRANCA,
                FormaPagamento.PIX, chave(), false);
        // Sem itens: quitou parte da Alcatra (mais antiga pelo id).
        assertThat(saldos.resumo(maria.getId()).emAberto()).hasSize(2);

        lancamentos.editarPagamento(pagamento.getId(), reais("27.34"), COBRANCA, FormaPagamento.PIX,
                java.util.Set.of(linguica.getId()));

        assertThat(saldos.resumo(maria.getId()).emAberto()).extracting(v -> v.vendaId()).containsExactly(alcatra.getId());
    }

    @Test
    void remarcarMudaSoOsVencidos() {
        LocalDate hoje = LocalDate.now(relogio);
        VendaFiado vencida = lancamentos.registrarVenda(maria.getId(), reais("80"), hoje.minusDays(10),
                hoje.minusDays(5), "alcatra", chave());
        VendaFiado venceHoje = lancamentos.registrarVenda(maria.getId(), reais("20"), hoje.minusDays(3),
                hoje, "frango", chave());
        VendaFiado futura = lancamentos.registrarVenda(maria.getId(), reais("50"), hoje.minusDays(1),
                hoje.plusDays(12), "linguiça", chave());

        int mudou = lancamentos.remarcarVencidos(maria.getId(), hoje.plusDays(7));

        assertThat(mudou).isEqualTo(2);
        assertThat(lancamentos.obterVenda(vencida.getId()).getDataCobranca()).isEqualTo(hoje.plusDays(7));
        assertThat(lancamentos.obterVenda(venceHoje.getId()).getDataCobranca()).isEqualTo(hoje.plusDays(7));
        assertThat(lancamentos.obterVenda(futura.getId()).getDataCobranca()).isEqualTo(hoje.plusDays(12));
        assertThat(historico.findAll().stream()
                .filter(h -> h.getEntidade().equals("VendaFiado") && h.getAcao().equals("EDITOU"))).hasSize(2);
    }

    @Test
    void remarcarDataPassadaFalha() {
        assertThatThrownBy(() -> lancamentos.remarcarVencidos(maria.getId(), LocalDate.now(relogio).minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Escolha uma data de hoje em diante");
    }

    @Test
    void pagamentoReenviadoNaoDuplicaNemPedeConfirmacao() {
        vender("50.00");
        String chave = chave();
        lancamentos.registrarPagamento(maria.getId(), reais("50.00"), COBRANCA, FormaPagamento.DINHEIRO, chave, false);
        lancamentos.registrarPagamento(maria.getId(), reais("50.00"), COBRANCA, FormaPagamento.DINHEIRO, chave, false);

        assertThat(saldo()).isEqualTo(reais("0.00"));
    }

    @Test
    void editarVendaGuardaValorAnterior() {
        VendaFiado venda = vender("100.00");

        lancamentos.editarVenda(venda.getId(), reais("120"), COMPRA, COBRANCA, null);

        HistoricoAlteracao linha = historico.findAll().stream()
                .filter(h -> h.getEntidade().equals("VendaFiado") && h.getAcao().equals("EDITOU"))
                .findFirst().orElseThrow();
        assertThat(linha.getEntidadeId()).isEqualTo(venda.getId());
        assertThat(linha.getAntes()).contains("100.00");
        assertThat(linha.getDepois()).contains("120.00");
        assertThat(saldo()).isEqualTo(reais("120.00"));
    }

    @Test
    void excluirERestaurarPagamento() {
        vender("80.00");
        Pagamento pagamento = lancamentos.registrarPagamento(
                maria.getId(), reais("30.00"), COBRANCA, FormaPagamento.DINHEIRO, chave(), false);
        assertThat(saldo()).isEqualTo(reais("50.00"));

        lancamentos.excluirPagamento(pagamento.getId());
        assertThat(saldo()).isEqualTo(reais("80.00"));

        lancamentos.restaurarPagamento(pagamento.getId());
        assertThat(saldo()).isEqualTo(reais("50.00"));
    }

    @Test
    void excluirERestaurarVendaGravaHistorico() {
        VendaFiado venda = vender("40.00");

        lancamentos.excluirVenda(venda.getId());
        assertThat(saldo()).isEqualTo(reais("0.00"));
        lancamentos.restaurarVenda(venda.getId());
        assertThat(saldo()).isEqualTo(reais("40.00"));

        assertThat(historico.findAll().stream()
                .filter(h -> h.getEntidade().equals("VendaFiado") && h.getEntidadeId().equals(venda.getId()))
                .map(HistoricoAlteracao::getAcao))
                .containsExactly("CRIOU", "EXCLUIU", "RESTAUROU");
    }
}
