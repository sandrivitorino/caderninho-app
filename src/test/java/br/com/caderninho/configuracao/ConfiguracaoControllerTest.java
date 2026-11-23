package br.com.caderninho.configuracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Transactional
@WithMockUser("mae")
class ConfiguracaoControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ConfiguracaoService configuracoes;

    @Test
    void padraoVemDaMigracao() {
        Configuracao c = configuracoes.obter();

        assertThat(c.getModeloMensagem()).isEqualTo("Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue:\n"
                + "{itens}\n"
                + "Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊");
        assertThat(c.getModeloMensagemParcial()).isEqualTo("Oi, {nome}! Tudo bem?\n"
                + "Recebemos parte do pagamento, R$ {pago}, no dia {data_pagamento}.\n"
                + "Ficou faltando R$ {valor} no açougue:\n"
                + "{itens}\n"
                + "Se preferir, pode pagar no Pix: {pix}.\n"
                + "Obrigada! 😊");
        assertThat(c.getHoraNotificacao()).isEqualTo(8);
        assertThat(c.getChavePix()).isNull();
    }

    @Test
    void telaMostraCamposEBotaoDeNotificacao() throws Exception {
        mvc.perform(get("/configuracoes"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chave Pix")))
                .andExpect(content().string(containsString("{link_extrato}")))
                .andExpect(content().string(containsString("<code>{itens}</code>")))
                .andExpect(content().string(containsString("name=\"modeloMensagemParcial\"")))
                .andExpect(content().string(containsString("<code>{pago}</code>")))
                .andExpect(content().string(containsString("Ativar notificações neste celular")));
    }

    @Test
    void salvar() throws Exception {
        mvc.perform(post("/configuracoes").with(csrf())
                        .param("chavePix", "acougue@pix.com")
                        .param("modeloMensagem", "Oi {nome}, são R$ {valor}.")
                        .param("horaNotificacao", "9"))
                .andExpect(redirectedUrl("/configuracoes"));

        Configuracao c = configuracoes.obter();
        assertThat(c.getChavePix()).isEqualTo("acougue@pix.com");
        assertThat(c.getModeloMensagem()).isEqualTo("Oi {nome}, são R$ {valor}.");
        assertThat(c.getHoraNotificacao()).isEqualTo(9);
    }

    @Test
    void salvarMensagemParcial() throws Exception {
        mvc.perform(post("/configuracoes").with(csrf())
                        .param("modeloMensagem", "Oi {nome}")
                        .param("modeloMensagemParcial", "Recebemos R$ {pago}, falta R$ {valor}")
                        .param("horaNotificacao", "8"))
                .andExpect(redirectedUrl("/configuracoes"));

        assertThat(configuracoes.obter().getModeloMensagemParcial()).isEqualTo("Recebemos R$ {pago}, falta R$ {valor}");
    }

    @Test
    void horaForaDoIntervaloFalha() {
        assertThatThrownBy(() -> configuracoes.salvar(null, "Oi", 23)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> configuracoes.salvar(null, "Oi", 4)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void modeloVazioMostraErro() throws Exception {
        mvc.perform(post("/configuracoes").with(csrf())
                        .param("modeloMensagem", " ")
                        .param("horaNotificacao", "8"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escreva o modelo da mensagem")));
    }
}
