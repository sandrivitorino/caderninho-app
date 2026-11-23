package br.com.caderninho.lancamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class) // hoje = 20/11/2026
@Transactional
@WithMockUser("mae")
class LancamentoControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired SaldoService saldos;
    @Autowired VendaFiadoRepository vendas;

    Cliente maria;

    @BeforeEach
    void criarCliente() {
        maria = clientes.criar("Maria", "11987654321", null);
    }

    private BigDecimal saldo() {
        return saldos.resumo(maria.getId()).saldo();
    }

    private VendaFiado vender(String valor) {
        return lancamentos.registrarVenda(maria.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 17), null, UUID.randomUUID().toString());
    }

    @Test
    void criaVendaComVirgula() throws Exception {
        mvc.perform(post("/vendas").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "85,50")
                        .param("dataCobranca", "2026-11-27")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));

        assertThat(saldo()).isEqualTo(new BigDecimal("85.50"));
        VendaFiado venda = vendas.findByClienteIdAndExcluidoEmIsNull(maria.getId()).get(0);
        assertThat(venda.getDataCobranca()).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(venda.getDataCompra()).isEqualTo(LocalDate.of(2026, 11, 20));
    }

    @Test
    void postDuplicadoNaoDuplica() throws Exception {
        String chave = UUID.randomUUID().toString();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/vendas").with(csrf())
                            .param("clienteId", maria.getId().toString())
                            .param("valor", "30")
                            .param("dataCobranca", "2026-11-27")
                            .param("chaveEnvio", chave))
                    .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        }

        assertThat(vendas.findByClienteIdAndExcluidoEmIsNull(maria.getId())).hasSize(1);
    }

    @Test
    void atalhosDeDataCobranca() throws Exception {
        mvc.perform(get("/vendas/nova").param("clienteId", maria.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Em 7 dias")))
                .andExpect(content().string(containsString("value=\"2026-11-27\"")))
                .andExpect(content().string(containsString("Dia 5")))
                .andExpect(content().string(containsString("value=\"2026-12-05\"")))
                .andExpect(content().string(containsString("Dia 10")))
                .andExpect(content().string(containsString("value=\"2026-12-10\"")))
                .andExpect(content().string(containsString("inputmode=\"decimal\"")))
                .andExpect(content().string(containsString("name=\"chaveEnvio\"")));
    }

    @Test
    void atalhoSalvaComUmToque() throws Exception {
        mvc.perform(post("/vendas").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "40")
                        .param("atalho", "2026-12-05")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));

        assertThat(vendas.findByClienteIdAndExcluidoEmIsNull(maria.getId()).get(0).getDataCobranca())
                .isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void semClienteVaiEscolherCliente() throws Exception {
        mvc.perform(get("/vendas/nova")).andExpect(redirectedUrl("/clientes?para=venda"));
        mvc.perform(get("/pagamentos/novo")).andExpect(redirectedUrl("/clientes?para=pagamento"));
    }

    @Test
    void valorInvalidoMostraErro() throws Exception {
        mvc.perform(post("/vendas").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "abc")
                        .param("dataCobranca", "2026-11-27")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Valor inválido")));

        assertThat(saldo()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void vendaSemDataMostraErro() throws Exception {
        mvc.perform(post("/vendas").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "40")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escolha quando vai pagar")));
    }

    @Test
    void pagamentoExcedenteMostraConfirmacao() throws Exception {
        vender("50.00");
        String chave = UUID.randomUUID().toString();

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "70")
                        .param("forma", "PIX")
                        .param("chaveEnvio", chave))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("O cliente deve só R$ 50,00. Registrar R$ 70,00 mesmo assim?")))
                .andExpect(content().string(containsString("name=\"confirmouExcedente\" value=\"true\"")));
        assertThat(saldo()).isEqualTo(new BigDecimal("50.00"));

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "70,00")
                        .param("forma", "PIX")
                        .param("chaveEnvio", chave)
                        .param("confirmouExcedente", "true"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(saldo()).isEqualTo(new BigDecimal("-20.00"));
    }

    @Test
    void formularioPagamentoSugereSaldo() throws Exception {
        vender("85.50");

        mvc.perform(get("/pagamentos/novo").param("clienteId", maria.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"85,50\"")));
    }

    private VendaFiado vender(String valor, String descricao) {
        return lancamentos.registrarVenda(maria.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 17), descricao, UUID.randomUUID().toString());
    }

    @Test
    void formularioPagamentoListaItensEmAberto() throws Exception {
        VendaFiado linguica = vender("27.34", "linguiça");

        mvc.perform(get("/pagamentos/novo").param("clienteId", maria.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"vendas\" value=\"" + linguica.getId() + "\"")))
                .andExpect(content().string(containsString("data-valor=\"27,34\"")))
                .andExpect(content().string(containsString("linguiça")));
    }

    @Test
    void pagamentoComItensQuitaOsEscolhidos() throws Exception {
        VendaFiado alcatra = vender("55.00", "Alcatra 3kg");
        VendaFiado linguica = vender("27.34", "linguiça");

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "27,34")
                        .param("forma", "PIX")
                        .param("vendas", linguica.getId().toString())
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                // a Alcatra continua vencida: o app pergunta quando cobrar o resto
                .andExpect(redirectedUrl("/clientes/" + maria.getId() + "/cobrar-resto"));

        assertThat(saldos.resumo(maria.getId()).emAberto()).extracting(v -> v.vendaId()).containsExactly(alcatra.getId());
    }

    @Test
    void pagamentoParcialPerguntaCobrarResto() throws Exception {
        VendaFiado picanha = vender("100.00", "picanha"); // venceu 17/11; hoje é 20/11

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "40,00")
                        .param("forma", "PIX")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId() + "/cobrar-resto"));

        mvc.perform(get("/clientes/" + maria.getId() + "/cobrar-resto"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ficou faltando R$ 60,00")))
                .andExpect(content().string(containsString("Em 7 dias")))
                .andExpect(content().string(containsString("value=\"2026-11-27\"")))
                .andExpect(content().string(containsString("Manter as datas como estão")));

        mvc.perform(post("/clientes/" + maria.getId() + "/cobrar-resto").with(csrf()).param("atalho", "2026-11-27"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(lancamentos.obterVenda(picanha.getId()).getDataCobranca()).isEqualTo(LocalDate.of(2026, 11, 27));
    }

    @Test
    void cobrarRestoComDataDigitada() throws Exception {
        VendaFiado picanha = vender("100.00", "picanha");

        mvc.perform(post("/clientes/" + maria.getId() + "/cobrar-resto").with(csrf()).param("novaData", "2026-12-15"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(lancamentos.obterVenda(picanha.getId()).getDataCobranca()).isEqualTo(LocalDate.of(2026, 12, 15));

        mvc.perform(post("/clientes/" + maria.getId() + "/cobrar-resto").with(csrf()).param("novaData", "2026-11-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escolha uma data de hoje em diante")));
    }

    @Test
    void quitouOsVencidosNaoPergunta() throws Exception {
        vender("100.00", "picanha"); // vencida
        lancamentos.registrarVenda(maria.getId(), new BigDecimal("50"), LocalDate.of(2026, 11, 19),
                LocalDate.of(2026, 11, 30), "alcatra", UUID.randomUUID().toString()); // ainda não venceu

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "100,00")
                        .param("forma", "PIX")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
    }

    @Test
    void editarPagamentoMostraItensMarcados() throws Exception {
        vender("55.00", "Alcatra 3kg");
        VendaFiado linguica = vender("27.34", "linguiça");
        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), new BigDecimal("27.34"),
                LocalDate.of(2026, 11, 18), FormaPagamento.PIX, UUID.randomUUID().toString(), false,
                java.util.Set.of(linguica.getId()));

        // Mesmo quitada por este pagamento, a linguiça aparece (marcada) para ela poder desmarcar.
        mvc.perform(get("/pagamentos/" + pagamento.getId() + "/editar"))
                .andExpect(content().string(containsString(
                        "name=\"vendas\" value=\"" + linguica.getId() + "\" data-valor=\"27,34\" checked=\"checked\"")));

        mvc.perform(post("/pagamentos/" + pagamento.getId()).with(csrf())
                        .param("valor", "27,34").param("data", "2026-11-18").param("forma", "PIX"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(lancamentos.obterPagamento(pagamento.getId()).getVendasQuitadas()).isEmpty();
    }

    @Test
    void formularioPagamentoTemSaldoParaOAviso() throws Exception {
        vender("85.50", "picanha");

        mvc.perform(get("/pagamentos/novo").param("clienteId", maria.getId().toString()))
                .andExpect(content().string(containsString("data-saldo=\"85,50\"")))
                .andExpect(content().string(containsString("id=\"aviso-restante\"")));
    }

    @Test
    void editarPagamentoUsaSaldoSemEle() throws Exception {
        vender("100.00", "picanha");
        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), new BigDecimal("40"),
                LocalDate.of(2026, 11, 18), FormaPagamento.PIX, UUID.randomUUID().toString(), false);

        // Sem este pagamento ele devia 100; o aviso parte daí.
        mvc.perform(get("/pagamentos/" + pagamento.getId() + "/editar"))
                .andExpect(content().string(containsString("data-saldo=\"100,00\"")));
    }

    @Test
    void confirmacaoDeExcedenteLevaOsItens() throws Exception {
        VendaFiado linguica = vender("27.34", "linguiça");

        mvc.perform(post("/pagamentos").with(csrf())
                        .param("clienteId", maria.getId().toString())
                        .param("valor", "50")
                        .param("vendas", linguica.getId().toString())
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "name=\"vendas\" value=\"" + linguica.getId() + "\"")));
    }

    @Test
    void editarVenda() throws Exception {
        VendaFiado venda = vender("100.00");

        mvc.perform(post("/vendas/" + venda.getId()).with(csrf())
                        .param("valor", "120")
                        .param("dataCompra", "2026-11-10")
                        .param("dataCobranca", "2026-11-17"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));

        assertThat(saldo()).isEqualTo(new BigDecimal("120.00"));
    }

    @Test
    void excluirPedeConfirmacao() throws Exception {
        VendaFiado venda = vender("100.00");

        mvc.perform(get("/vendas/" + venda.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("onclick=\"return confirm('Excluir este lançamento?')\"")));

        mvc.perform(post("/vendas/" + venda.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(saldo()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void editarEExcluirPagamento() throws Exception {
        vender("100.00");
        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), new BigDecimal("30"),
                LocalDate.of(2026, 11, 18), FormaPagamento.DINHEIRO, UUID.randomUUID().toString(), false);

        mvc.perform(get("/pagamentos/" + pagamento.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"30,00\"")))
                .andExpect(content().string(containsString("onclick=\"return confirm('Excluir este lançamento?')\"")));

        mvc.perform(post("/pagamentos/" + pagamento.getId()).with(csrf())
                        .param("valor", "40")
                        .param("data", "2026-11-18")
                        .param("forma", "PIX"))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(saldo()).isEqualTo(new BigDecimal("60.00"));

        mvc.perform(post("/pagamentos/" + pagamento.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));
        assertThat(saldo()).isEqualTo(new BigDecimal("100.00"));
    }
}
