package br.com.caderninho.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.configuracao.ConfiguracaoService;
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

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Import(ApoioNotificacao.class)
@Transactional
@WithMockUser("mae")
class AgendadorNotificacoesTest {

    @Autowired AgendadorNotificacoes agendador;
    @Autowired ApoioNotificacao.RelogioAjustavel relogio;
    @Autowired ApoioNotificacao.EnviadorFalso enviador;
    @Autowired ClienteService clientes;
    @Autowired LancamentoService lancamentos;
    @Autowired ConfiguracaoService configuracoes;
    @Autowired EnvioNotificacaoRepository envios;

    @BeforeEach
    void limpar() {
        enviador.enviadas.clear();
    }

    private void venda(String valor, LocalDate cobranca) {
        Cliente c = clientes.criar("Cliente " + UUID.randomUUID(), null, null);
        lancamentos.registrarVenda(c.getId(), new BigDecimal(valor), LocalDate.of(2026, 11, 1), cobranca, null,
                UUID.randomUUID().toString());
    }

    @Test
    void naoEnviaDuasVezesNoMesmoDia() {
        relogio.ajustar("2026-11-20T11:00:00Z"); // sexta, 8h em Brasília
        venda("80.00", LocalDate.of(2026, 11, 20));

        agendador.executar();
        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::corpo)
                .containsExactly("🔔 1 cobrança vence hoje (R$ 80,00)");
    }

    @Test
    void foraDoHorarioNaoEnvia() {
        relogio.ajustar("2026-11-20T12:00:00Z"); // 9h em Brasília; padrão é 8h
        venda("80.00", LocalDate.of(2026, 11, 20));

        agendador.executar();

        assertThat(enviador.enviadas).isEmpty();
    }

    @Test
    void respeitaHoraConfigurada() {
        configuracoes.salvar(null, "Oi", 9);
        relogio.ajustar("2026-11-20T12:00:00Z"); // 9h em Brasília
        venda("80.00", LocalDate.of(2026, 11, 20));

        agendador.executar();

        assertThat(enviador.enviadas).hasSize(1);
    }

    @Test
    void usaDataDeBrasilia() {
        // 01h de terça (24/11) em UTC = 22h de segunda (23/11) em Brasília.
        configuracoes.salvar(null, "Oi", 22);
        relogio.ajustar("2026-11-24T01:00:00Z");
        venda("50.00", LocalDate.of(2026, 11, 20)); // atrasado
        venda("30.00", LocalDate.of(2026, 11, 23)); // vence "hoje" em Brasília

        agendador.executar();

        assertThat(enviador.enviadas).extracting(Notificacao::tipo).containsExactly("DIARIA", "SEMANAL");
        assertThat(enviador.enviadas.get(0).corpo()).isEqualTo("🔔 1 cobrança vence hoje (R$ 30,00)");
        assertThat(envios.existsByTipoAndData("DIARIA", LocalDate.of(2026, 11, 23))).isTrue();
    }
}
