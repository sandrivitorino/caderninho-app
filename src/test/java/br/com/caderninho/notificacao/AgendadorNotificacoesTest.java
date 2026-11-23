package br.com.caderninho.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.LancamentoService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Relógio em UTC: Brasília = UTC − 3h (6h em Brasília = 09:00Z). */
@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Import(ApoioNotificacao.class)
@Transactional
@WithMockUser("mae")
class AgendadorNotificacoesTest {

    private static final LocalDate SEXTA = LocalDate.of(2026, 11, 20);

    @Autowired AgendadorNotificacoes agendador;
    @Autowired ApoioNotificacao.RelogioAjustavel relogio;
    @Autowired ApoioNotificacao.EnviadorFalso enviador;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired EnvioNotificacaoRepository envios;

    @BeforeEach
    void limpar() {
        enviador.enviadas.clear();
    }

    private Cliente venda(String nome, String valor, LocalDate cobranca) {
        Cliente c = clientes.criar(nome, null, null);
        lancamentos.registrarVenda(c.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 1), cobranca, null,
                UUID.randomUUID().toString());
        return c;
    }

    private void pagamento(Cliente c, String valor) {
        lancamentos.registrarPagamento(c.getId(), new BigDecimal(valor), SEXTA, FormaPagamento.PIX,
                UUID.randomUUID().toString(), false);
    }

    @Test
    void enviaAs6hComNome() {
        relogio.ajustar("2026-11-20T09:00:00Z");
        venda("Clara", "80.00", SEXTA);

        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::corpo)
                .containsExactly("🔔 Vence hoje: Clara (R$ 80,00)");
    }

    @Test
    void cadaHorarioEnviaUmaVez() {
        venda("Clara", "80.00", SEXTA);

        relogio.ajustar("2026-11-20T13:00:00Z"); // 10h
        agendador.executar();
        agendador.executar();
        relogio.ajustar("2026-11-20T17:00:00Z"); // 14h
        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::tipo)
                .containsExactly("VENCE_HOJE_10H", "VENCE_HOJE_14H");
    }

    @Test
    void foraDosHorariosNaoEnvia() {
        relogio.ajustar("2026-11-20T12:00:00Z"); // 9h
        venda("Clara", "80.00", SEXTA);

        agendador.executar();

        assertThat(enviador.enviadas).isEmpty();
    }

    @Test
    void quemPagouSaiDoProximoAviso() {
        Cliente clara = venda("Clara", "80.00", SEXTA);
        relogio.ajustar("2026-11-20T09:00:00Z"); // 6h
        agendador.executar();

        pagamento(clara, "80.00");
        relogio.ajustar("2026-11-20T13:00:00Z"); // 10h
        agendador.executar();

        assertThat(enviador.enviadas).hasSize(1);
    }

    @Test
    void pagouParteApareceComOQueFalta() {
        Cliente clara = venda("Clara", "80.00", SEXTA);
        pagamento(clara, "30.00");
        relogio.ajustar("2026-11-20T09:00:00Z");

        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::corpo)
                .containsExactly("🔔 Vence hoje: Clara (R$ 50,00)");
    }

    @Test
    void atrasadoNaoNotifica() {
        // 23/11/2026 é segunda-feira: nem o antigo resumo semanal de atrasados existe mais.
        relogio.ajustar("2026-11-23T09:00:00Z");
        venda("Clara", "80.00", LocalDate.of(2026, 11, 22));

        agendador.executar();

        assertThat(enviador.enviadas).isEmpty();
    }

    @Test
    void usaDataDeBrasiliaAs22h() {
        // 01h de terça (24/11) em UTC = 22h de segunda (23/11) em Brasília.
        relogio.ajustar("2026-11-24T01:00:00Z");
        venda("Clara", "30.00", LocalDate.of(2026, 11, 23));

        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::corpo)
                .containsExactly("🔔 Vence hoje: Clara (R$ 30,00)");
        assertThat(envios.existsByTipoAndData("VENCE_HOJE_22H", LocalDate.of(2026, 11, 23))).isTrue();
    }
}
