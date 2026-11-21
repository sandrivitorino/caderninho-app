package br.com.caderninho.extrato;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class)
@Transactional
class ExtratoControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;

    Cliente maria;
    VendaFiado alcatra;

    @BeforeEach
    void dados() {
        maria = clientes.criar("Maria Aparecida", "11987654321", "filha da Dona Lurdes");
        alcatra = venda("60.00", "2kg alcatra");
        venda("45.50", "1kg picanha");
        lancamentos.registrarPagamento(maria.getId(), new BigDecimal("20.00"), LocalDate.of(2026, 11, 15),
                FormaPagamento.PIX, UUID.randomUUID().toString(), false);
    }

    private VendaFiado venda(String valor, String descricao) {
        return lancamentos.registrarVenda(maria.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 30), descricao, UUID.randomUUID().toString());
    }

    @Test
    void extratoAbreSemLogin() throws Exception {
        mvc.perform(get("/e/" + maria.getTokenExtrato()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("R$ 85,50")))
                .andExpect(content().string(containsString("2kg alcatra")))
                .andExpect(content().string(containsString("Pix")));
    }

    @Test
    void mostraSoPrimeiroNomeESemObservacao() throws Exception {
        mvc.perform(get("/e/" + maria.getTokenExtrato()))
                .andExpect(content().string(containsString("Maria")))
                .andExpect(content().string(not(containsString("Aparecida"))))
                .andExpect(content().string(not(containsString("Lurdes"))))
                .andExpect(content().string(not(containsString("98765"))));
    }

    @Test
    void semLinksParaOSistemaMesmoLogado() throws Exception {
        mvc.perform(get("/e/" + maria.getTokenExtrato()).with(user("mae")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("href=\"/clientes"))))
                .andExpect(content().string(not(containsString("Ajustes"))));
    }

    @Test
    void mostraDoCaderno() throws Exception {
        lancamentos.registrarDividaCaderno(maria.getId(), new BigDecimal("40.00"), LocalDate.of(2026, 11, 5),
                "carnes de outubro", UUID.randomUUID().toString());

        mvc.perform(get("/e/" + maria.getTokenExtrato()))
                .andExpect(content().string(containsString("Do caderno: carnes de outubro")));
    }

    @Test
    void tokenInvalido404() throws Exception {
        mvc.perform(get("/e/naoexiste")).andExpect(status().isNotFound());
    }

    @Test
    void naoMostraExcluidos() throws Exception {
        lancamentos.excluirVenda(alcatra.getId());

        mvc.perform(get("/e/" + maria.getTokenExtrato()))
                .andExpect(content().string(not(containsString("2kg alcatra"))))
                .andExpect(content().string(containsString("R$ 25,50")));
    }

    @Test
    void novoLinkInvalidaAntigo() throws Exception {
        String antigo = maria.getTokenExtrato();

        mvc.perform(post("/clientes/" + maria.getId() + "/novo-link-extrato").with(csrf()).with(user("mae")))
                .andExpect(redirectedUrl("/clientes/" + maria.getId()));

        String novo = clientes.obter(maria.getId()).getTokenExtrato();
        mvc.perform(get("/e/" + antigo)).andExpect(status().isNotFound());
        mvc.perform(get("/e/" + novo)).andExpect(status().isOk());
    }

    @Test
    void clienteExcluidoDa404() throws Exception {
        clientes.excluir(maria.getId());

        mvc.perform(get("/e/" + maria.getTokenExtrato())).andExpect(status().isNotFound());
    }

    @Test
    void paginaDoClienteMostraLinkECopiar() throws Exception {
        mvc.perform(get("/clientes/" + maria.getId()).with(user("mae")))
                .andExpect(content().string(containsString("http://localhost/e/" + maria.getTokenExtrato())))
                .andExpect(content().string(containsString("Copiar link do extrato")))
                .andExpect(content().string(containsString("Gerar novo link")));
    }
}
