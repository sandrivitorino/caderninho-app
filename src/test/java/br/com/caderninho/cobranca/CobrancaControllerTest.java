package br.com.caderninho.cobranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.configuracao.ConfiguracaoService;
import br.com.caderninho.lancamento.LancamentoService;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class) // hoje = 20/11/2026
@Transactional
@WithMockUser("mae")
class CobrancaControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired ConfiguracaoService configuracoes;

    private void venda(Cliente c, String valor, LocalDate cobranca) {
        lancamentos.registrarVenda(c.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 1), cobranca, null,
                UUID.randomUUID().toString());
    }

    @Test
    void jaCobreiMarcaSemAbrirWhatsApp() throws Exception {
        Cliente lucia = clientes.criar("Lúcia", null, null); // sem WhatsApp: cobrou pessoalmente
        venda(lucia, "42.00", LocalDate.of(2026, 11, 18));

        mvc.perform(post("/clientes/" + lucia.getId() + "/ja-cobrei").with(csrf()))
                .andExpect(redirectedUrl("/clientes/" + lucia.getId()))
                .andExpect(flash().attribute("aviso", "Marcado como cobrado hoje ✔"));

        assertThat(clientes.obter(lucia.getId()).getCobradoEm()).isEqualTo(RelogioFixo.AGORA);
    }

    @Test
    void jaCobreiNaTelaHojeVoltaParaHoje() throws Exception {
        Cliente lucia = clientes.criar("Lúcia", null, null);
        venda(lucia, "42.00", LocalDate.of(2026, 11, 18));

        mvc.perform(post("/clientes/" + lucia.getId() + "/ja-cobrei").with(csrf()).param("voltar", "/"))
                .andExpect(redirectedUrl("/"));
        // Endereço de fora do app não é aceito como "voltar".
        mvc.perform(post("/clientes/" + lucia.getId() + "/ja-cobrei").with(csrf()).param("voltar", "//site.com"))
                .andExpect(redirectedUrl("/clientes/" + lucia.getId()));
    }

    @Test
    void botaoJaCobreiNasTelas() throws Exception {
        Cliente lucia = clientes.criar("Lúcia", null, null);
        venda(lucia, "42.00", LocalDate.of(2026, 11, 18));

        // "Já cobrei" agora abre a pergunta "como foi?".
        mvc.perform(get("/clientes/" + lucia.getId()))
                .andExpect(content().string(containsString("/clientes/" + lucia.getId() + "/como-foi")))
                .andExpect(content().string(containsString("Já cobrei")));
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("/clientes/" + lucia.getId() + "/como-foi?voltar=/")));
    }

    @Test
    void confirmarEnvioPergunta() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", "11987654321", null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(get("/clientes/" + ana.getId() + "/confirmar-envio").param("voltar", "/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Você enviou a cobrança para Ana Paula?")))
                .andExpect(content().string(containsString("Sim, enviei")))
                .andExpect(content().string(containsString("Não enviei")))
                .andExpect(content().string(containsString("/clientes/" + ana.getId() + "/whatsapp")));

        // "Sim, enviei" marca a cobrança e volta para a tela Hoje.
        mvc.perform(post("/clientes/" + ana.getId() + "/ja-cobrei").with(csrf()).param("voltar", "/"))
                .andExpect(redirectedUrl("/"));
        assertThat(clientes.obter(ana.getId()).getCobradoEm()).isEqualTo(RelogioFixo.AGORA);
    }

    @Test
    void botaoCobrarAbreWhatsAppEConfirmacao() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", "11987654321", null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/clientes/" + ana.getId() + "/whatsapp\"")))
                .andExpect(content().string(containsString("/clientes/" + ana.getId() + "/confirmar-envio?voltar=/")));
        mvc.perform(get("/clientes/" + ana.getId()))
                .andExpect(content().string(containsString("href=\"/clientes/" + ana.getId() + "/whatsapp\"")));
    }

    @Test
    void botoesBuscamOLinkDiretoDoWhatsApp() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", "11987654321", null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));
        String atributo = "data-link-whatsapp=\"/clientes/" + ana.getId() + "/whatsapp/link\"";

        mvc.perform(get("/")).andExpect(content().string(containsString(atributo)));
        mvc.perform(get("/clientes/" + ana.getId())).andExpect(content().string(containsString(atributo)));
        mvc.perform(get("/clientes/" + ana.getId() + "/confirmar-envio"))
                .andExpect(content().string(containsString(atributo)));
    }

    @Test
    void linkDiretoParaOAndroid() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", "11987654321", null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(get("/clientes/" + ana.getId() + "/whatsapp/link").header("User-Agent", MensagemCobrancaTest.ANDROID))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.startsWith(
                        "intent://send/?phone=5511987654321&text=Oi%2C%20Ana%21")));
        // Buscar o link não marca nada: só conta depois que ela confirma o envio.
        assertThat(clientes.obter(ana.getId()).getCobradoEm()).isNull();
    }

    @Test
    void linkDiretoSemTelefoneOuSemDividaVemVazio() throws Exception {
        Cliente semTelefone = clientes.criar("José", null, null);
        venda(semTelefone, "10.00", LocalDate.of(2026, 11, 15));
        Cliente semDivida = clientes.criar("Bia", "11987654321", null);

        mvc.perform(get("/clientes/" + semTelefone.getId() + "/whatsapp/link")).andExpect(status().isNoContent());
        mvc.perform(get("/clientes/" + semDivida.getId() + "/whatsapp/link")).andExpect(status().isNoContent());
    }

    @Test
    void comoFoiMostraAsOpcoes() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", null, null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(get("/clientes/" + ana.getId() + "/como-foi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("E aí, como foi?")))
                .andExpect(content().string(containsString("Pagou")))
                .andExpect(content().string(containsString("Vai pagar outro dia")))
                .andExpect(content().string(containsString("Ainda não respondeu")))
                .andExpect(content().string(containsString("value=\"2026-11-27\"")))
                .andExpect(content().string(containsString("R$ 130,00")));
    }

    @Test
    void comoFoiPagouMarcaEAbrePagamento() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", null, null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(post("/clientes/" + ana.getId() + "/como-foi/pagou").with(csrf()))
                .andExpect(redirectedUrl("/pagamentos/novo?clienteId=" + ana.getId()));
        assertThat(clientes.obter(ana.getId()).getCobradoEm()).isEqualTo(RelogioFixo.AGORA);
    }

    @Test
    void combinadoRemarcaOVencidoEGuardaAData() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", null, null);
        var vencida = lancamentos.registrarVenda(ana.getId(), new BigDecimal("130.00"), LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 15), "picanha", UUID.randomUUID().toString());
        var futura = lancamentos.registrarVenda(ana.getId(), new BigDecimal("50.00"), LocalDate.of(2026, 11, 19),
                LocalDate.of(2026, 12, 5), "linguiça", UUID.randomUUID().toString());

        mvc.perform(post("/clientes/" + ana.getId() + "/combinado").with(csrf())
                        .param("atalho", "2026-11-30").param("voltar", "/"))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("aviso", "Combinado pra 30/11 ✔"));

        Cliente depois = clientes.obter(ana.getId());
        assertThat(depois.getCombinadoPara()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(depois.getCobradoEm()).isEqualTo(RelogioFixo.AGORA);
        assertThat(lancamentos.obterVenda(vencida.getId()).getDataCobranca()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(lancamentos.obterVenda(futura.getId()).getDataCobranca()).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void combinadoComDataPassadaMostraErro() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", null, null);
        venda(ana, "130.00", LocalDate.of(2026, 11, 15));

        mvc.perform(post("/clientes/" + ana.getId() + "/combinado").with(csrf()).param("novaData", "2026-11-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escolha uma data de hoje em diante")));
        assertThat(clientes.obter(ana.getId()).getCombinadoPara()).isNull();
    }

    @Test
    void quemPagouParteRecebeMensagemDeParcial() throws Exception {
        Cliente ana = clientes.criar("Ana Paula", "11987654321", null);
        lancamentos.registrarVenda(ana.getId(), new BigDecimal("180.00"), LocalDate.of(2026, 11, 5),
                LocalDate.of(2026, 11, 18), "picanha 1,5kg", UUID.randomUUID().toString());
        lancamentos.registrarPagamento(ana.getId(), new BigDecimal("150.00"), LocalDate.of(2026, 11, 18),
                br.com.caderninho.lancamento.FormaPagamento.PIX, UUID.randomUUID().toString(), false);

        MvcResult resultado = mvc.perform(get("/clientes/" + ana.getId() + "/whatsapp"))
                .andExpect(status().isFound()).andReturn();

        String location = resultado.getResponse().getHeader("Location");
        String texto = URLDecoder.decode(location.substring(location.indexOf("text=") + 5), StandardCharsets.UTF_8);
        assertThat(texto).isEqualTo("Oi, Ana! Tudo bem?\n"
                + "Recebemos parte do pagamento, R$ 150,00, no dia 18/11.\n"
                + "Ficou faltando R$ 30,00 no açougue:\n"
                + "• picanha 1,5kg: faltam R$ 30,00 de R$ 180,00 (pra 18/11)\n"
                + "Obrigada! 😊");
    }

    @Test
    void noAndroidCobrarAbreDiretoNaConversa() throws Exception {
        Cliente maria = clientes.criar("Maria Aparecida", "(11) 98765-4321", null);
        venda(maria, "100.00", LocalDate.of(2026, 11, 18));

        MvcResult resultado = mvc.perform(get("/clientes/" + maria.getId() + "/whatsapp")
                        .header("User-Agent", MensagemCobrancaTest.ANDROID))
                .andExpect(status().isFound())
                .andReturn();

        assertThat(resultado.getResponse().getHeader("Location"))
                .startsWith("intent://send/?phone=5511987654321&text=Oi%2C%20Maria%21")
                .contains("#Intent;scheme=whatsapp;");
    }

    @Test
    void abrirWhatsAppNaoMarca() throws Exception {
        Cliente maria = clientes.criar("Maria Aparecida", "(11) 98765-4321", null);
        venda(maria, "100.00", LocalDate.of(2026, 11, 18));
        venda(maria, "50.00", LocalDate.of(2026, 11, 30));

        MvcResult resultado = mvc.perform(get("/clientes/" + maria.getId() + "/whatsapp"))
                .andExpect(status().isFound())
                .andReturn();

        String location = resultado.getResponse().getHeader("Location");
        assertThat(location).startsWith("https://wa.me/5511987654321?text=");
        String texto = URLDecoder.decode(location.substring(location.indexOf("text=") + 5), StandardCharsets.UTF_8);
        // Cobra o total (150) e lista cada compra, dizendo o que já venceu.
        assertThat(texto).startsWith("Oi, Maria! Tudo bem? Passando pra lembrar do valor de R$ 150,00 do açougue:\n"
                + "• 01/11 Compra (venceu 18/11): R$ 100,00\n"
                + "• 01/11 Compra (vence 30/11): R$ 50,00\n");
        // Abrir o WhatsApp não marca nada: só conta depois que ela confirma o envio.
        assertThat(clientes.obter(maria.getId()).getCobradoEm()).isNull();
    }

    @Test
    void mensagemLevaLinkDoExtrato() throws Exception {
        configuracoes.salvar(null, "Oi {nome}, veja: {link_extrato}");
        Cliente maria = clientes.criar("Maria", "11987654321", null);
        venda(maria, "30.00", LocalDate.of(2026, 11, 18));

        MvcResult resultado = mvc.perform(get("/clientes/" + maria.getId() + "/whatsapp"))
                .andExpect(status().isFound()).andReturn();

        String location = resultado.getResponse().getHeader("Location");
        String texto = URLDecoder.decode(location.substring(location.indexOf("text=") + 5), StandardCharsets.UTF_8);
        assertThat(texto).isEqualTo("Oi Maria, veja: http://localhost/e/" + maria.getTokenExtrato());
    }

    @Test
    void semVencidoCobraOSaldo() throws Exception {
        Cliente maria = clientes.criar("Maria", "11987654321", null);
        venda(maria, "50.00", LocalDate.of(2026, 11, 30));

        MvcResult resultado = mvc.perform(get("/clientes/" + maria.getId() + "/whatsapp"))
                .andExpect(status().isFound()).andReturn();

        String location = resultado.getResponse().getHeader("Location");
        String texto = URLDecoder.decode(location.substring(location.indexOf("text=") + 5), StandardCharsets.UTF_8);
        assertThat(texto).contains("valor de R$ 50,00").contains("(vence 30/11): R$ 50,00");
    }

    @Test
    void semTelefoneAvisa() throws Exception {
        Cliente jose = clientes.criar("José", null, null);
        venda(jose, "30.00", LocalDate.of(2026, 11, 18));

        mvc.perform(get("/clientes/" + jose.getId() + "/whatsapp"))
                .andExpect(redirectedUrl("/clientes/" + jose.getId()))
                .andExpect(flash().attribute("aviso", "Adicione o WhatsApp do cliente"));

        assertThat(clientes.obter(jose.getId()).getCobradoEm()).isNull();
    }

    @Test
    void semDividaAvisa() throws Exception {
        Cliente ana = clientes.criar("Ana", "11987654321", null);

        mvc.perform(get("/clientes/" + ana.getId() + "/whatsapp"))
                .andExpect(redirectedUrl("/clientes/" + ana.getId()))
                .andExpect(flash().attribute("aviso", "Este cliente não deve nada"));
    }

    @Test
    void paginaDoClienteHabilitaCobrarSoComWhatsApp() throws Exception {
        Cliente maria = clientes.criar("Maria", "11987654321", null);
        venda(maria, "30.00", LocalDate.of(2026, 11, 18));
        Cliente jose = clientes.criar("José", null, null);
        venda(jose, "30.00", LocalDate.of(2026, 11, 18));

        mvc.perform(get("/clientes/" + maria.getId()))
                .andExpect(content().string(containsString("<a class=\"botao whatsapp\" target=\"_blank\"")));
        mvc.perform(get("/clientes/" + jose.getId()))
                .andExpect(content().string(containsString("Adicione o WhatsApp do cliente")));
    }
}
