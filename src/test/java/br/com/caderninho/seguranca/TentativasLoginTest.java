package br.com.caderninho.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TentativasLoginTest {

    private static final String IP = "200.1.2.3";

    private RelogioAjustavel relogio;
    private TentativasLogin tentativas;

    @BeforeEach
    void preparar() {
        relogio = new RelogioAjustavel(Instant.parse("2026-12-01T12:00:00Z"));
        tentativas = new TentativasLogin(relogio);
    }

    @Test
    void bloqueiaNaQuintaSenhaErrada() {
        errar(4);
        assertThat(tentativas.bloqueado(IP)).isFalse();

        errar(1);
        assertThat(tentativas.bloqueado(IP)).isTrue();
    }

    @Test
    void desbloqueiaDepoisDeQuinzeMinutos() {
        errar(5);

        relogio.avancar(Duration.ofMinutes(14));
        assertThat(tentativas.bloqueado(IP)).isTrue();

        relogio.avancar(Duration.ofMinutes(1));
        assertThat(tentativas.bloqueado(IP)).isFalse();
    }

    @Test
    void loginCertoZeraAsTentativas() {
        errar(4);
        tentativas.acertou(IP);
        errar(4);

        assertThat(tentativas.bloqueado(IP)).isFalse();
    }

    @Test
    void errosForaDaJanelaDeQuinzeMinutosNaoSeSomam() {
        errar(4);
        relogio.avancar(Duration.ofMinutes(16));
        errar(1);

        assertThat(tentativas.bloqueado(IP)).isFalse();
    }

    @Test
    void cadaEnderecoTemSuaPropriaContagem() {
        errar(5);

        assertThat(tentativas.bloqueado("200.9.9.9")).isFalse();
    }

    private void errar(int vezes) {
        for (int i = 0; i < vezes; i++) {
            tentativas.falhou(IP);
        }
    }

    private static final class RelogioAjustavel extends Clock {

        private Instant agora;

        RelogioAjustavel(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
