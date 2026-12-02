package br.com.caderninho.seguranca;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class SegurancaTest {

    @Autowired
    MockMvc mvc;

    @Test
    void telaDeLoginNeutraComBoiCarregando() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1 class=\"nome-app\">Caderninho</h1>")))
                .andExpect(content().string(containsString("class=\"boi-carregando\"")))
                .andExpect(content().string(containsString("Abrindo o caderninho…")))
                .andExpect(content().string(containsString("/js/entrar.js")))
                // A página é pública (inclusive a tela de carregamento): não identifica o negócio.
                .andExpect(content().string(not(containsString("Açougue"))))
                .andExpect(content().string(not(containsString("Cici"))));
    }

    @Test
    void appInstaladoSeChamaCaderninho() throws Exception {
        mvc.perform(get("/manifest.json"))
                .andExpect(content().string(containsString("\"name\": \"Caderninho\"")))
                .andExpect(content().string(not(containsString("Açougue"))));
    }

    @Test
    void cacheDoAppRenovadoParaIconeNovo() throws Exception {
        mvc.perform(get("/sw.js")).andExpect(content().string(containsString("caderninho-v4")));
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
    void cincoSenhasErradasBloqueiamAteASenhaCerta() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(login("senha-errada", "10.0.0.5")).andExpect(redirectedUrl("/login?error"));
        }

        mvc.perform(login("mae123", "10.0.0.5"))
                .andExpect(redirectedUrl("/login?bloqueado"))
                .andExpect(unauthenticated());
        mvc.perform(login("mae123", "10.0.0.6")).andExpect(authenticated().withUsername("mae"));
    }

    @Test
    void telaDeLoginAvisaDoBloqueio() throws Exception {
        mvc.perform(get("/login").param("bloqueado", ""))
                .andExpect(content().string(containsString("Muitas tentativas erradas. Tente de novo em 15 minutos.")));
    }

    @Test
    @WithMockUser(roles = "USUARIO")
    void adminSoParaAdmin() throws Exception {
        mvc.perform(get("/admin/historico")).andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder login(String senha, String ip) {
        return post("/login")
                .param("username", "mae")
                .param("password", senha)
                .with(csrf())
                .with(requisicao -> {
                    requisicao.setRemoteAddr(ip);
                    return requisicao;
                });
    }
}
