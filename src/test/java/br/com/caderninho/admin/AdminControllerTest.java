package br.com.caderninho.admin;

import static org.assertj.core.api.Assertions.assertThat;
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
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class)
@Transactional
@WithMockUser("mae")
class AdminControllerTest {

    private static final RequestPostProcessor ADMIN = user("admin").roles("USUARIO", "ADMIN");
    private static final RequestPostProcessor MAE = user("mae").roles("USUARIO");

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired SaldoService saldos;

    Cliente maria;
    VendaFiado venda;

    @BeforeEach
    void dados() {
        maria = clientes.criar("Maria", null, null);
        venda = lancamentos.registrarVenda(maria.getId(), new BigDecimal("100.00"), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 30), "2kg alcatra", UUID.randomUUID().toString());
    }

    @Test
    void adminVeHistorico() throws Exception {
        lancamentos.excluirVenda(venda.getId());

        mvc.perform(get("/admin/historico").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EXCLUIU")))
                .andExpect(content().string(containsString("VendaFiado")))
                .andExpect(content().string(containsString("mae")))
                .andExpect(content().string(containsString("2kg alcatra")))
                .andExpect(content().string(containsString("/admin/restaurar/VendaFiado/" + venda.getId())));
    }

    @Test
    void restaurarDevolveVenda() throws Exception {
        lancamentos.excluirVenda(venda.getId());
        assertThat(saldos.resumo(maria.getId()).saldo()).isEqualTo(new BigDecimal("0.00"));

        mvc.perform(post("/admin/restaurar/VendaFiado/" + venda.getId()).with(csrf()).with(ADMIN))
                .andExpect(redirectedUrl("/admin/historico"));

        assertThat(saldos.resumo(maria.getId()).saldo()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void restaurarPagamentoECliente() throws Exception {
        Pagamento pagamento = lancamentos.registrarPagamento(maria.getId(), new BigDecimal("40.00"),
                LocalDate.of(2026, 11, 15), FormaPagamento.PIX, UUID.randomUUID().toString(), false);
        lancamentos.excluirPagamento(pagamento.getId());
        clientes.excluir(maria.getId());

        mvc.perform(post("/admin/restaurar/Pagamento/" + pagamento.getId()).with(csrf()).with(ADMIN))
                .andExpect(redirectedUrl("/admin/historico"));
        mvc.perform(post("/admin/restaurar/Cliente/" + maria.getId()).with(csrf()).with(ADMIN))
                .andExpect(redirectedUrl("/admin/historico"));

        assertThat(clientes.buscar("maria")).contains(maria);
        assertThat(saldos.resumo(maria.getId()).saldo()).isEqualTo(new BigDecimal("60.00"));
    }

    @Test
    void usuarioComumNaoAcessa() throws Exception {
        lancamentos.excluirVenda(venda.getId());

        mvc.perform(get("/admin/historico").with(MAE)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/restaurar/VendaFiado/" + venda.getId()).with(csrf()).with(MAE))
                .andExpect(status().isForbidden());

        assertThat(saldos.resumo(maria.getId()).saldo()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void entidadeDesconhecidaDa404() throws Exception {
        mvc.perform(post("/admin/restaurar/Outra/1").with(csrf()).with(ADMIN)).andExpect(status().isNotFound());
    }

    @Test
    void linkAdminSoParaAdmin() throws Exception {
        mvc.perform(get("/clientes").with(ADMIN)).andExpect(content().string(containsString("href=\"/admin/historico\"")));
        mvc.perform(get("/clientes").with(MAE)).andExpect(content().string(not(containsString("/admin/historico"))));
    }
}
