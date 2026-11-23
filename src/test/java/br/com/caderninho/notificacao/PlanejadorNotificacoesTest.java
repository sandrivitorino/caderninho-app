package br.com.caderninho.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.caderninho.notificacao.PlanejadorNotificacoes.Devedor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlanejadorNotificacoesTest {

    private static Devedor d(String nome, String valor) {
        return new Devedor(nome, new BigDecimal(valor));
    }

    private static String corpo(List<Devedor> devedores) {
        return PlanejadorNotificacoes.venceHoje(devedores, "VENCE_HOJE_06H").orElseThrow().corpo();
    }

    @Test
    void umSo() {
        assertThat(corpo(List.of(d("Clara Teste", "120.00"))))
                .isEqualTo("🔔 Vence hoje: Clara Teste (R$ 120,00)");
    }

    @Test
    void doisEmOrdemAlfabetica() {
        assertThat(corpo(List.of(d("Cliente Teste", "50.00"), d("Clara Teste", "120.00"))))
                .isEqualTo("🔔 Vencem hoje: Clara Teste (R$ 120,00), Cliente Teste (R$ 50,00)");
    }

    @Test
    void acentoNaOrdemCerta() {
        assertThat(corpo(List.of(d("Fábio", "10.00"), d("Érica", "10.00"), d("ana", "10.00"))))
                .isEqualTo("🔔 Vencem hoje: ana (R$ 10,00), Érica (R$ 10,00), Fábio (R$ 10,00)");
    }

    @Test
    void maisDeTres() {
        assertThat(corpo(List.of(d("Ana", "10.00"), d("Bia", "10.00"), d("Caio", "10.00"),
                d("Davi", "10.00"), d("Edu", "10.00"))))
                .isEqualTo("🔔 Vencem hoje: Ana (R$ 10,00), Bia (R$ 10,00), Caio (R$ 10,00), "
                        + "+ 2 outros (total R$ 50,00)");
    }

    @Test
    void maisUmOutroNoSingular() {
        assertThat(corpo(List.of(d("Ana", "10.00"), d("Bia", "10.00"), d("Caio", "10.00"), d("Davi", "5.00"))))
                .endsWith("+ 1 outro (total R$ 35,00)");
    }

    @Test
    void nomesRepetidosAparecem() {
        assertThat(corpo(List.of(d("Maria", "10.00"), d("Maria", "20.00"))))
                .isEqualTo("🔔 Vencem hoje: Maria (R$ 10,00), Maria (R$ 20,00)");
    }

    @Test
    void valorZeroFicaDeFora() {
        assertThat(corpo(List.of(d("Pagou", "0.00"), d("Deve", "30.00"))))
                .isEqualTo("🔔 Vence hoje: Deve (R$ 30,00)");
    }

    @Test
    void ninguemNaoNotifica() {
        assertThat(PlanejadorNotificacoes.venceHoje(List.of(d("Pagou", "0.00")), "X")).isEmpty();
        assertThat(PlanejadorNotificacoes.venceHoje(List.of(), "X")).isEmpty();
    }

    @Test
    void tipoETituloEUrl() {
        Optional<Notificacao> n = PlanejadorNotificacoes.venceHoje(List.of(d("Ana", "1.00")), "VENCE_HOJE_10H");
        assertThat(n).get().extracting(Notificacao::tipo, Notificacao::titulo, Notificacao::url)
                .containsExactly("VENCE_HOJE_10H", "Açougue", "/");
    }
}
