package br.com.caderninho.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.lancamento.LancamentoService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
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
@Import(RelogioFixo.class)
@Transactional
@WithMockUser("mae")
class ClienteControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired br.com.caderninho.saldo.SaldoService saldos;

    /** POST de novo cliente com as linhas "Já deve do caderno?" (valor, data, descrição). */
    private org.springframework.test.web.servlet.ResultActions criarCom(String nome, String chave, String[]... linhas)
            throws Exception {
        var req = post("/clientes").with(csrf()).param("nome", nome).param("chaveEnvio", chave);
        for (String[] l : linhas) {
            req.param("cadernoValor", l[0]).param("cadernoCobranca", l[1]).param("cadernoDescricao", l[2]);
        }
        return mvc.perform(req);
    }

    private Long idDe(String busca) {
        return clientes.buscar(busca).get(0).getId();
    }

    @Test
    void novoClienteComSaldoAnterior() throws Exception {
        criarCom("Joana Prado", UUID.randomUUID().toString(), new String[] {"120,50", "2026-11-30", ""})
                .andExpect(status().is3xxRedirection());

        // Um único valor com vírgula não pode ser quebrado em "120" e "50".
        mvc.perform(get("/clientes/" + idDe("joana")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Joana Prado")))
                .andExpect(content().string(containsString("Do caderno")))
                .andExpect(content().string(containsString("R$ 120,50")));
    }

    @Test
    void novoClienteComVariosItensDoCaderno() throws Exception {
        criarCom("Joana", UUID.randomUUID().toString(),
                new String[] {"60", "2026-11-10", "alcatra 2kg"},
                new String[] {"90", "2026-11-15", "picanha"},
                new String[] {"25,50", "2026-11-20", ""})
                .andExpect(status().is3xxRedirection());

        Long id = idDe("joana");
        assertThat(saldos.resumo(id).saldo()).isEqualTo(new BigDecimal("175.50"));
        mvc.perform(get("/clientes/" + id))
                .andExpect(content().string(containsString("Do caderno: alcatra 2kg")))
                .andExpect(content().string(containsString("Do caderno: picanha")));
    }

    @Test
    void linhasEmBrancoIgnoradas() throws Exception {
        criarCom("Joana", UUID.randomUUID().toString(),
                new String[] {"", "", ""}, new String[] {"", "", "só descrição"})
                .andExpect(status().is3xxRedirection());

        assertThat(saldos.resumo(idDe("joana")).saldo()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void itemSemDataMostraErro() throws Exception {
        criarCom("Joana", UUID.randomUUID().toString(), new String[] {"60", "", "alcatra"})
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Informe quando vai pagar o que já deve")))
                .andExpect(content().string(containsString("value=\"alcatra\"")));

        assertThat(clientes.buscar("joana")).isEmpty();
    }

    @Test
    void itensDoCadernoTemChavesDistintas() throws Exception {
        criarCom("Joana", UUID.randomUUID().toString(),
                new String[] {"60", "2026-11-10", "a"}, new String[] {"60", "2026-11-10", "a"})
                .andExpect(status().is3xxRedirection());

        assertThat(lancamentos.vendasDoCliente(idDe("joana"))).hasSize(2);
    }

    @Test
    void formularioUsaMascaras() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);

        mvc.perform(get("/clientes/novo"))
                .andExpect(content().string(containsString("data-mascara=\"telefone\"")))
                .andExpect(content().string(containsString("data-mascara=\"dinheiro\"")))
                .andExpect(content().string(containsString("/js/mascaras.js")));
        mvc.perform(get("/vendas/nova").param("clienteId", joana.getId().toString()))
                .andExpect(content().string(containsString("data-mascara=\"dinheiro\"")));
        mvc.perform(get("/pagamentos/novo").param("clienteId", joana.getId().toString()))
                .andExpect(content().string(containsString("data-mascara=\"dinheiro\"")));
    }

    @Test
    void telefoneInvalidoMostraErro() throws Exception {
        mvc.perform(post("/clientes").with(csrf()).param("nome", "Joana").param("telefone", "(11) 3456-7890")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WhatsApp inválido: use (DDD) 9XXXX-XXXX")));
    }

    @Test
    void formularioTemBotaoAdicionarItem() throws Exception {
        mvc.perform(get("/clientes/novo"))
                .andExpect(content().string(containsString("+ adicionar item")))
                .andExpect(content().string(containsString("/js/itens-caderno.js")))
                .andExpect(content().string(containsString("name=\"cadernoValor\"")));
    }

    @Test
    void nomeEmBrancoMostraErro() throws Exception {
        mvc.perform(post("/clientes").with(csrf()).param("nome", " ").param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Informe o nome do cliente")));
    }

    @Test
    void listaMostraSaldoEBusca() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);
        clientes.criar("Pedro", null, null);
        lancamentos.registrarVenda(joana.getId(), new BigDecimal("42.00"), null, LocalDate.of(2026, 11, 30),
                null, UUID.randomUUID().toString());

        mvc.perform(get("/clientes").param("q", "JOANA"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Joana")))
                .andExpect(content().string(containsString("R$ 42,00")))
                .andExpect(content().string(not(containsString("Pedro"))));
    }

    @Test
    void novoClienteFicaFixoNaTela() throws Exception {
        // O botão fica preso embaixo (acima do menu), sem precisar rolar a lista.
        mvc.perform(get("/clientes"))
                .andExpect(content().string(containsString(
                        "<div class=\"acoes-fixas\">\n        <a class=\"botao principal\" href=\"/clientes/novo\">+ Novo cliente</a>")));
    }

    @Test
    void escolherClienteParaVendaLevaAoFormulario() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);

        mvc.perform(get("/clientes").param("para", "venda"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/vendas/nova?clienteId=" + joana.getId())));
    }

    @Test
    void paginaMostraHistoricoComEditar() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);
        var venda = lancamentos.registrarVenda(joana.getId(), new BigDecimal("42.00"), null,
                LocalDate.of(2026, 11, 30), "2kg alcatra", UUID.randomUUID().toString());

        mvc.perform(get("/clientes/" + joana.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2kg alcatra")))
                .andExpect(content().string(containsString("/vendas/" + venda.getId() + "/editar")))
                .andExpect(content().string(containsString("/vendas/nova?clienteId=" + joana.getId())))
                .andExpect(content().string(containsString("/pagamentos/novo?clienteId=" + joana.getId())));
    }

    @Test
    void faltaPagarMostraRestante() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);
        lancamentos.registrarVenda(joana.getId(), new BigDecimal("55.00"), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 15), "Alcatra 3kg", UUID.randomUUID().toString());
        lancamentos.registrarVenda(joana.getId(), new BigDecimal("64.90"), LocalDate.of(2026, 11, 19),
                LocalDate.of(2026, 12, 5), "linguiça toscana", UUID.randomUUID().toString());
        // 55,00 quitam a Alcatra; 12,50 abatem da linguiça, que fica com 52,40.
        lancamentos.registrarPagamento(joana.getId(), new BigDecimal("67.50"), LocalDate.of(2026, 11, 20),
                br.com.caderninho.lancamento.FormaPagamento.PIX, UUID.randomUUID().toString(), false);

        String html = mvc.perform(get("/clientes/" + joana.getId())).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String faltaPagar = html.substring(html.indexOf("Falta pagar"), html.indexOf("Ver itens pagos e pagamentos"));

        assertThat(faltaPagar).contains("linguiça toscana", "R$ 52,40", "(de R$ 64,90)", "vence 05/12")
                .doesNotContain("Alcatra");
        assertThat(html).contains("Ver itens pagos e pagamentos (3)");
    }

    @Test
    void semDividaNaoListaItens() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);

        mvc.perform(get("/clientes/" + joana.getId()))
                .andExpect(content().string(containsString("Nada para pagar.")));
    }

    @Test
    void editarCliente() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);

        mvc.perform(post("/clientes/" + joana.getId()).with(csrf())
                        .param("nome", "Joana Prado").param("telefone", "11987654321"))
                .andExpect(redirectedUrl("/clientes/" + joana.getId()));

        assertThat(clientes.obter(joana.getId()).getNome()).isEqualTo("Joana Prado");
    }

    @Test
    void excluirCliente() throws Exception {
        Cliente joana = clientes.criar("Joana", null, null);

        mvc.perform(get("/clientes/" + joana.getId() + "/editar"))
                .andExpect(content().string(containsString("onclick=\"return confirm('Excluir este cliente?')\"")));
        mvc.perform(post("/clientes/" + joana.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/clientes"));

        assertThat(clientes.buscar("joana")).isEmpty();
    }

    @Test
    void clienteInexistenteDa404() throws Exception {
        mvc.perform(get("/clientes/999999")).andExpect(status().isNotFound());
    }
}
