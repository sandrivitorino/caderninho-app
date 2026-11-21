package br.com.caderninho.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.saldo.ResumoCliente;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlanejadorNotificacoesTest {

    private static final LocalDate QUINTA = LocalDate.of(2026, 11, 19);
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 23);

    /** Um resumo só com o que importa para as notificações. */
    private static ResumoCliente resumo(String venceHoje, String atrasado) {
        BigDecimal hoje = new BigDecimal(venceHoje);
        BigDecimal atraso = new BigDecimal(atrasado);
        return new ResumoCliente(hoje.add(atraso), hoje.add(atraso), hoje, atraso, null, List.of());
    }

    @Test
    void diariaSoComVencimentoHoje() {
        List<Notificacao> lista = PlanejadorNotificacoes.planejar(List.of(
                resumo("200.00", "0.00"), resumo("110.00", "0.00"), resumo("0.00", "50.00")), QUINTA);

        assertThat(lista).containsExactly(
                new Notificacao("DIARIA", "Açougue", "🔔 2 cobranças vencem hoje (R$ 310,00)", "/"));
    }

    @Test
    void semanalNaSegunda() {
        List<Notificacao> lista = PlanejadorNotificacoes.planejar(List.of(
                resumo("0.00", "50.00"), resumo("0.00", "70.00"), resumo("0.00", "0.00")), SEGUNDA);

        assertThat(lista).containsExactly(
                new Notificacao("SEMANAL", "Açougue", "⏰ 2 clientes em atraso (R$ 120,00)", "/"));
    }

    @Test
    void atrasadoForaDaSegundaNaoNotifica() {
        assertThat(PlanejadorNotificacoes.planejar(List.of(resumo("0.00", "50.00")), QUINTA)).isEmpty();
    }

    @Test
    void singular() {
        assertThat(PlanejadorNotificacoes.planejar(List.of(resumo("80.00", "0.00")), QUINTA))
                .extracting(Notificacao::corpo)
                .containsExactly("🔔 1 cobrança vence hoje (R$ 80,00)");
        assertThat(PlanejadorNotificacoes.planejar(List.of(resumo("0.00", "80.00")), SEGUNDA))
                .extracting(Notificacao::corpo)
                .containsExactly("⏰ 1 cliente em atraso (R$ 80,00)");
    }

    @Test
    void segundaComAsDuasCoisasMandaAsDuas() {
        List<Notificacao> lista = PlanejadorNotificacoes.planejar(List.of(
                resumo("30.00", "0.00"), resumo("0.00", "40.00")), SEGUNDA);

        assertThat(lista).extracting(Notificacao::tipo).containsExactly("DIARIA", "SEMANAL");
    }

    @Test
    void semNadaNaoNotifica() {
        assertThat(PlanejadorNotificacoes.planejar(List.of(resumo("0.00", "0.00")), SEGUNDA)).isEmpty();
        assertThat(PlanejadorNotificacoes.planejar(List.of(), SEGUNDA)).isEmpty();
    }
}
