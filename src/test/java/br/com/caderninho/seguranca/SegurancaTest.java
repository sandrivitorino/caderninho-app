package br.com.caderninho.seguranca;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class SegurancaTest {

    @Autowired
    MockMvc mvc;

    @Test
    void telaDeLoginTemNomeDoAcougueEBoiCarregando() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caderninho do <span>Açougue do Cici</span>")))
                .andExpect(content().string(containsString("class=\"boi-carregando\"")))
                .andExpect(content().string(containsString("Abrindo o caderninho…")))
                .andExpect(content().string(containsString("/js/entrar.js")));
    }

    @Test
    void telaDeCarregamentoEscondidaNaoCobreOLogin() throws Exception {
        // O "display: flex" da tela anulava o atributo hidden: uma camada invisível
        // ficava por cima do formulário e ninguém conseguia digitar.
        mvc.perform(get("/css/app.css"))
                .andExpect(content().string(containsString(".tela-carregando[hidden] { display: none; }")));
    }

    @Test
    void semLoginRedirecionaParaLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginComCredenciaisDevFunciona() throws Exception {
        mvc.perform(formLogin().user("mae").password("mae123")).andExpect(authenticated().withUsername("mae"));
    }

    @Test
    @WithMockUser(roles = "USUARIO")
    void adminSoParaAdmin() throws Exception {
        mvc.perform(get("/admin/historico")).andExpect(status().isForbidden());
    }
}
