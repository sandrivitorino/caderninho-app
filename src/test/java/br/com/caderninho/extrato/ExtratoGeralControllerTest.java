package br.com.caderninho.extrato;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.caderninho.RelogioFixo;
import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.LancamentoService;
import java.math.BigDecimal;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@Import(RelogioFixo.class) // hoje = sexta, 20/11/2026
@Transactional
@WithMockUser("mae")
class ExtratoGeralControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;

    @Test
    void mostraTotaisEDias() throws Exception {
        Cliente clara = clientes.criar("Clara Souza", null, null);
        lancamentos.registrarVenda(clara.getId(), new BigDecimal("27.34"), LocalDate.of(2026, 11, 20),
                LocalDate.of(2026, 11, 27), "linguiça", UUID.randomUUID().toString());
        lancamentos.registrarPagamento(clara.getId(), new BigDecimal("20.00"), LocalDate.of(2026, 11, 20),
                FormaPagamento.PIX, UUID.randomUUID().toString(), false);

        mvc.perform(get("/extrato").param("periodo", "mes"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vendido fiado")))
                .andExpect(content().string(containsString("R$ 27,34")))
                .andExpect(content().string(containsString("Recebido")))
                .andExpect(content().string(containsString("R$ 20,00")))
                .andExpect(content().string(containsString("Sexta, 20/11")))
                .andExpect(content().string(containsString("Clara Souza")))
                .andExpect(content().string(containsString("linguiça")))
                .andExpect(content().string(containsString("Pagamento (Pix)")))
                .andExpect(content().string(containsString("/clientes/" + clara.getId())));
    }

    @Test
    void semLancamentosMostraMensagem() throws Exception {
        mvc.perform(get("/extrato").param("periodo", "mes-passado"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nada lançado neste período.")));
    }

    @Test
    void periodosEAbaNoMenu() throws Exception {
        mvc.perform(get("/extrato"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/extrato?periodo=semana\"")))
                .andExpect(content().string(containsString("href=\"/extrato?periodo=mes-passado\"")))
                .andExpect(content().string(containsString("href=\"/extrato\"")));
    }
}
