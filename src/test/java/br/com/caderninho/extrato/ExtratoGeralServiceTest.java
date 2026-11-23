package br.com.caderninho.extrato;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.LancamentoService;
import br.com.caderninho.lancamento.VendaFiado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class) // hoje = sexta, 20/11/2026
@Transactional
@WithMockUser("mae")
class ExtratoGeralServiceTest {

    @Autowired ExtratoGeralService extrato;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;

    private static LocalDate dia(int mes, int dia) {
        return LocalDate.of(2026, mes, dia);
    }

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }

    private VendaFiado venda(Cliente c, String valor, LocalDate compra, String descricao) {
        return lancamentos.registrarVenda(c.getId(), reais(valor), compra, dia(12, 30), descricao,
                UUID.randomUUID().toString());
    }

    private void pagamento(Cliente c, String valor, LocalDate data, FormaPagamento forma) {
        lancamentos.registrarPagamento(c.getId(), reais(valor), data, forma, UUID.randomUUID().toString(), true);
    }

    @BeforeEach
    void dados() {
        Cliente ana = clientes.criar("Ana", null, null);
        venda(ana, "100.00", dia(11, 20), "picanha");
        venda(ana, "50.00", dia(11, 5), "alcatra");
        lancamentos.registrarDividaCaderno(ana.getId(), reais("300"), dia(11, 30), "do papel", UUID.randomUUID().toString());
        pagamento(ana, "30.00", dia(11, 20), FormaPagamento.PIX);
        pagamento(ana, "20.00", dia(11, 10), FormaPagamento.DINHEIRO);
        pagamento(ana, "15.00", dia(10, 31), FormaPagamento.PIX);

        Cliente bruno = clientes.criar("Bruno", null, null);
        venda(bruno, "40.00", dia(11, 19), "linguiça");
        VendaFiado excluida = venda(bruno, "10.00", dia(11, 20), "excluída");
        lancamentos.excluirVenda(excluida.getId());
    }

    @Test
    void totaisEDiasDoMes() {
        ExtratoGeral e = extrato.montar(Periodo.MES);

        // Dívida do caderno (300) e venda excluída (10) ficam de fora.
        assertThat(e.vendido()).isEqualTo(reais("190.00"));
        assertThat(e.recebido()).isEqualTo(reais("50.00"));
        assertThat(e.recebidoPorForma()).containsEntry(FormaPagamento.PIX, reais("30.00"))
                .containsEntry(FormaPagamento.DINHEIRO, reais("20.00"))
                .doesNotContainKey(FormaPagamento.OUTRO);
        assertThat(e.dias().keySet()).containsExactly(dia(11, 20), dia(11, 19), dia(11, 10), dia(11, 5));
        assertThat(e.dias().get(dia(11, 20))).extracting(LinhaExtrato::descricao)
                .containsExactlyInAnyOrder("picanha", "Pagamento (Pix)");
        assertThat(e.dias().get(dia(11, 19)).get(0).cliente()).isEqualTo("Bruno");
    }

    @Test
    void mesPassado() {
        ExtratoGeral e = extrato.montar(Periodo.MES_PASSADO);

        assertThat(e.vendido()).isEqualTo(reais("0.00"));
        assertThat(e.recebido()).isEqualTo(reais("15.00"));
        assertThat(e.inicio()).isEqualTo(dia(10, 1));
        assertThat(e.fim()).isEqualTo(dia(10, 31));
    }

    @Test
    void hoje() {
        ExtratoGeral e = extrato.montar(Periodo.HOJE);

        assertThat(e.vendido()).isEqualTo(reais("100.00"));
        assertThat(e.recebido()).isEqualTo(reais("30.00"));
        assertThat(e.dias().keySet()).containsExactly(dia(11, 20));
    }
}
