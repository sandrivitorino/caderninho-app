package br.com.caderninho.notificacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(ApoioNotificacao.class)
@Transactional
class PushControllerTest {

    @Autowired MockMvc mvc;
    @Autowired InscricaoPushRepository inscricoes;
    @Autowired ApoioNotificacao.EnviadorFalso enviador;

    @BeforeEach
    void limpar() {
        enviador.enviadas.clear();
    }

    private static String json(String auth) {
        return """
                {"endpoint":"https://fcm.googleapis.com/fcm/send/abc123","expirationTime":null,
                 "keys":{"p256dh":"BNcRdreALRFXTkOOUHK1EtK2wtaz5Ry4YfYCA_0QTpQtUbVlUls0VJXg7A8u-Ts1XbjhazAkj7I99e8QcYP7DkM","auth":"%s"}}
                """.formatted(auth);
    }

    @Test
    void inscricaoUpsert() throws Exception {
        for (String auth : new String[] {"tBHItJI5svbpez7KI4CCXg", "novoAuthDoMesmoCelular"}) {
            mvc.perform(post("/push/inscrever").with(csrf()).with(user("mae"))
                            .contentType(MediaType.APPLICATION_JSON).content(json(auth)))
                    .andExpect(status().isNoContent());
        }

        assertThat(inscricoes.findAll()).hasSize(1);
        assertThat(inscricoes.findAll().get(0).getAuth()).isEqualTo("novoAuthDoMesmoCelular");
    }

    @Test
    void inscreverExigeLogin() throws Exception {
        mvc.perform(post("/push/inscrever").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("x")))
                .andExpect(status().is3xxRedirection());
        assertThat(inscricoes.findAll()).isEmpty();
    }

    @Test
    void chavePublica() throws Exception {
        mvc.perform(get("/push/chave-publica").with(user("mae")))
                .andExpect(status().isOk())
                .andExpect(content().string("chave-publica-de-teste"));
    }

    @Test
    void adminTestaNotificacao() throws Exception {
        mvc.perform(post("/admin/testar-notificacao").with(csrf()).with(user("admin").roles("USUARIO", "ADMIN")))
                .andExpect(status().is3xxRedirection());

        assertThat(enviador.enviadas).extracting(Notificacao::corpo).containsExactly("Teste do Caderninho ✔");
    }

    @Test
    void usuarioComumNaoTestaNotificacao() throws Exception {
        mvc.perform(post("/admin/testar-notificacao").with(csrf()).with(user("mae").roles("USUARIO")))
                .andExpect(status().isForbidden());
        assertThat(enviador.enviadas).isEmpty();
    }

    @Test
    void arquivosDoPwaSaoPublicos() throws Exception {
        mvc.perform(get("/manifest.json")).andExpect(status().isOk());
        mvc.perform(get("/sw.js")).andExpect(status().isOk());
        mvc.perform(get("/icones/icone-192.png")).andExpect(status().isOk());
        mvc.perform(get("/icones/icone-512.png")).andExpect(status().isOk());
    }
}
