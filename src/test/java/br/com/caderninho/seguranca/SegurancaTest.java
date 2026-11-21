package br.com.caderninho.seguranca;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
