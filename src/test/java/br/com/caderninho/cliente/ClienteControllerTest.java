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

    @Test
    void novoClienteComSaldoAnterior() throws Exception {
        mvc.perform(post("/clientes").with(csrf())
                        .param("nome", "Joana Prado")
                        .param("telefone", "(11) 98765-4321")
                        .param("saldoAnterior", "120")
                        .param("saldoAnteriorCobranca", "2026-11-30")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().is3xxRedirection());

        List<Cliente> achados = clientes.buscar("joana");
        assertThat(achados).hasSize(1);
        Long id = achados.get(0).getId();

        mvc.perform(get("/clientes/" + id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Joana Prado")))
                .andExpect(content().string(containsString("Saldo anterior")))
                .andExpect(content().string(containsString("R$ 120,00")));
    }

    @Test
    void novoClienteRedirecionaParaPaginaDele() throws Exception {
        mvc.perform(post("/clientes").with(csrf()).param("nome", "Pedro").param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/clientes/" + clientes.buscar("pedro").get(0).getId()));
    }

    @Test
    void saldoAnteriorSemDataMostraErro() throws Exception {
        mvc.perform(post("/clientes").with(csrf())
                        .param("nome", "Joana")
                        .param("saldoAnterior", "120")
                        .param("chaveEnvio", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Informe quando vai pagar o saldo anterior")));

        assertThat(clientes.buscar("joana")).isEmpty();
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
