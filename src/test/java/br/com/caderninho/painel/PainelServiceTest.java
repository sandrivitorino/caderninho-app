package br.com.caderninho.painel;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.LancamentoService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class) // hoje = 20/11/2026
@Transactional
@WithMockUser("mae")
class PainelServiceTest {

    @Autowired PainelService painel;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;

    private static LocalDate dia(int mes, int dia) {
        return LocalDate.of(2026, mes, dia);
    }

    private void venda(Cliente c, String valor, LocalDate compra, LocalDate cobranca) {
        lancamentos.registrarVenda(c.getId(), new BigDecimal(valor), compra, cobranca, null, UUID.randomUUID().toString());
    }

    private void pagamento(Cliente c, String valor, LocalDate data) {
        lancamentos.registrarPagamento(c.getId(), new BigDecimal(valor), data, FormaPagamento.PIX,
                UUID.randomUUID().toString(), true);
    }

    @Test
    void totais() {
        // A: deve 100, atrasado desde 18/11 (pagou 10 neste mês).
        Cliente a = clientes.criar("Ana", "11987654321", null);
        venda(a, "110.00", dia(11, 1), dia(11, 18));
        pagamento(a, "10.00", dia(11, 10));
        // B: crédito de 20 (pagou 50 no mês passado e 20 neste mês).
        Cliente b = clientes.criar("Bruno", null, null);
        venda(b, "50.00", dia(10, 10), dia(10, 15));
        pagamento(b, "50.00", dia(10, 20));
        pagamento(b, "20.00", dia(11, 5));
        // C: deve 40, vence hoje.
        Cliente c = clientes.criar("Carla", null, null);
        venda(c, "40.00", dia(11, 13), dia(11, 20));

        Painel resultado = painel.montar();

        assertThat(resultado.dinheiroNaRua()).isEqualTo(new BigDecimal("140.00"));
        assertThat(resultado.recebidoNoMes()).isEqualTo(new BigDecimal("30.00"));
        assertThat(resultado.vencidos()).extracting(LinhaVencido::nome).containsExactly("Ana", "Carla");
        assertThat(resultado.vencidos().get(0).diasAtraso()).isEqualTo(2);
        assertThat(resultado.vencidos().get(0).valorVencido()).isEqualTo(new BigDecimal("100.00"));
        assertThat(resultado.vencidos().get(0).podeCobrar()).isTrue();
        assertThat(resultado.vencidos().get(1).diasAtraso()).isZero();
        assertThat(resultado.vencidos().get(1).podeCobrar()).isFalse();
    }

    @Test
    void pagaramUmaParte() {
        // Pagou uma parte e ainda deve (não venceu): aparece.
        Cliente antonio = clientes.criar("Antônio", null, null);
        venda(antonio, "64.90", dia(11, 19), dia(12, 5));
        pagamento(antonio, "12.50", dia(11, 20));
        // Nunca pagou nada: não aparece.
        Cliente pedro = clientes.criar("Pedro", null, null);
        venda(pedro, "150.00", dia(11, 20), dia(11, 30));
        // Pagou tudo no mês passado e comprou de novo: não aparece.
        Cliente velho = clientes.criar("Velho", null, null);
        venda(velho, "50.00", dia(10, 1), dia(10, 10));
        pagamento(velho, "50.00", dia(10, 10));
        venda(velho, "30.00", dia(11, 15), dia(11, 30));
        // Pagou uma parte mas ainda tem algo vencido: fica só em "Vencidos".
        Cliente vera = clientes.criar("Vera", null, null);
        venda(vera, "100.00", dia(11, 1), dia(11, 15));
        pagamento(vera, "40.00", dia(11, 18));

        Painel resultado = painel.montar();

        assertThat(resultado.vaoPagarDepois()).containsExactly(
                new LinhaDepois(antonio.getId(), "Antônio", new BigDecimal("52.40"), dia(12, 5),
                        new BigDecimal("12.50"), null));
        assertThat(resultado.vencidos()).extracting(LinhaVencido::nome).containsExactly("Vera");
    }

    private Cliente comVendaVencida(String nome) {
        Cliente c = clientes.criar(nome, null, null);
        venda(c, "130.00", dia(11, 1), dia(11, 15));
        return c;
    }

    @Test
    void quemCombinouUmaDiaApareceEmVaoPagarDepois() {
        Cliente ana = comVendaVencida("Ana");
        lancamentos.remarcarVencidos(ana.getId(), dia(11, 30));
        clientes.registrarCombinado(ana.getId(), dia(11, 30));

        Painel resultado = painel.montar();

        assertThat(resultado.vencidos()).isEmpty();
        assertThat(resultado.vaoPagarDepois()).containsExactly(
                new LinhaDepois(ana.getId(), "Ana", new BigDecimal("130.00"), dia(11, 30), null, dia(11, 30)));
    }

    @Test
    void combinadoParaHojeVoltaParaVencidos() {
        Cliente ana = comVendaVencida("Ana");
        lancamentos.remarcarVencidos(ana.getId(), dia(11, 20)); // hoje
        clientes.registrarCombinado(ana.getId(), dia(11, 20));

        Painel resultado = painel.montar();

        assertThat(resultado.vaoPagarDepois()).isEmpty();
        assertThat(resultado.vencidos()).singleElement()
                .satisfies(l -> assertThat(l.combinouHoje()).isTrue());
    }

    @Test
    void combinadoVencidoVaiParaVencidos() {
        Cliente ana = comVendaVencida("Ana");
        clientes.registrarCombinado(ana.getId(), dia(11, 15)); // combinado antigo: já passou

        Painel resultado = painel.montar();

        assertThat(resultado.vaoPagarDepois()).isEmpty();
        assertThat(resultado.vencidos()).singleElement()
                .satisfies(l -> assertThat(l.combinouHoje()).isFalse());
    }

    @Test
    void clienteComDividaAindaNaoVencidaNaoApareceNosVencidos() {
        Cliente d = clientes.criar("Davi", null, null);
        venda(d, "25.00", dia(11, 19), dia(11, 27));

        Painel resultado = painel.montar();

        assertThat(resultado.dinheiroNaRua()).isEqualTo(new BigDecimal("25.00"));
        assertThat(resultado.vencidos()).isEmpty();
    }
}
