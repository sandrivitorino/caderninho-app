package br.com.caderninho.painel;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.caderninho.RelogioFixo;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class)
@WithMockUser
class PainelControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean PainelService painel;

    @Test
    void mostraTotaisFormatados() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("140.00"), new BigDecimal("30.00"), List.of(
                new LinhaVencido(1L, "Ana", new BigDecimal("100.00"), 2, true, Instant.parse("2026-11-19T13:00:00Z"), false),
                new LinhaVencido(3L, "Carla", new BigDecimal("40.00"), 0, false, null, true)), List.of()));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("R$ 140,00")))
                .andExpect(content().string(containsString("Recebido em novembro")))
                .andExpect(content().string(containsString("href=\"/extrato?periodo=mes\"")))
                .andExpect(content().string(containsString("R$ 30,00")))
                .andExpect(content().string(containsString("+ Venda fiado")))
                .andExpect(content().string(containsString("+ Pagamento")))
                .andExpect(content().string(containsString("há 2 dias")))
                .andExpect(content().string(containsString("vence hoje")))
                .andExpect(content().string(containsString("cobrado em 19/11")));
    }

    @Test
    void semWhatsAppMostraDicaVisivel() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("40.00"), new BigDecimal("0.00"), List.of(
                new LinhaVencido(3L, "Carla", new BigDecimal("40.00"), 0, false, null, true)), List.of()));

        // No celular não existe "passar o mouse": a dica precisa estar escrita na tela.
        mvc.perform(get("/"))
                .andExpect(content().string(containsString(">adicione o WhatsApp do cliente<")));
    }

    private static LinhaDepois depois(long id, String nome, String falta, int mes, int dia, String pago,
                                      boolean combinou) {
        java.time.LocalDate data = java.time.LocalDate.of(2026, mes, dia);
        return new LinhaDepois(id, nome, new BigDecimal(falta), data, pago == null ? null : new BigDecimal(pago),
                combinou ? data : null);
    }

    @Test
    void mostraVaoPagarDepois() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("182.40"), new BigDecimal("12.50"), List.of(),
                List.of(depois(5L, "Ana Paula", "130.00", 11, 30, null, true),
                        depois(7L, "Antônio Carlos", "52.40", 12, 5, "360.00", false))));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Vão pagar depois")))
                .andExpect(content().string(containsString("combinou pra 30/11")))
                .andExpect(content().string(containsString("pagou R$ 360,00 · resto dia 05/12")))
                .andExpect(content().string(containsString("R$ 52,40")))
                .andExpect(content().string(containsString("/clientes/7")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Ver todos"))));
    }

    @Test
    void verTodos() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("252.40"), new BigDecimal("0.00"), List.of(),
                List.of(depois(1L, "Clara", "30.00", 11, 28, "80.00", false),
                        depois(5L, "Ana Paula", "130.00", 11, 30, null, true),
                        depois(7L, "Antônio Carlos", "52.40", 12, 5, "360.00", false))));

        // Na tela Hoje, só os 2 primeiros e o link para ver todos.
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Clara")))
                .andExpect(content().string(containsString("Ana Paula")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Antônio Carlos"))))
                .andExpect(content().string(containsString("Ver todos (3)")))
                .andExpect(content().string(containsString("href=\"/vao-pagar-depois\"")));

        mvc.perform(get("/vao-pagar-depois"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Clara")))
                .andExpect(content().string(containsString("Ana Paula")))
                .andExpect(content().string(containsString("Antônio Carlos")));
    }

    @Test
    void combinouPraHojeApareceNosVencidos() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("40.00"), new BigDecimal("0.00"), List.of(
                new LinhaVencido(3L, "Carla", new BigDecimal("40.00"), 0, true, null, true)), List.of()));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("combinou pra hoje")));
    }

    @Test
    void semVencidosMostraMensagemTranquila() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("0.00"), new BigDecimal("0.00"), List.of(), List.of()));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ninguém com conta vencida")))
                .andExpect(content().string(not(containsString("cobrado em"))));
    }
}
