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
                new LinhaVencido(1L, "Ana", new BigDecimal("100.00"), 2, true, Instant.parse("2026-11-19T13:00:00Z")),
                new LinhaVencido(3L, "Carla", new BigDecimal("40.00"), 0, false, null)), List.of()));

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
                new LinhaVencido(3L, "Carla", new BigDecimal("40.00"), 0, false, null)), List.of()));

        // No celular não existe "passar o mouse": a dica precisa estar escrita na tela.
        mvc.perform(get("/"))
                .andExpect(content().string(containsString(">adicione o WhatsApp do cliente<")));
    }

    @Test
    void mostraQuemPagouUmaParte() throws Exception {
        when(painel.montar()).thenReturn(new Painel(new BigDecimal("52.40"), new BigDecimal("12.50"), List.of(),
                List.of(new LinhaParcial(7L, "Antônio Carlos", new BigDecimal("52.40"), java.time.LocalDate.of(2026, 12, 5)))));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Pagaram uma parte")))
                .andExpect(content().string(containsString("Antônio Carlos")))
                .andExpect(content().string(containsString("falta R$ 52,40")))
                .andExpect(content().string(containsString("cobrar em 05/12")))
                .andExpect(content().string(containsString("/clientes/7")));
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
