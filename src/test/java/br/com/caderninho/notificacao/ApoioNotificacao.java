package br.com.caderninho.notificacao;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Para os testes de notificação: um relógio que o teste pode mudar e um enviador falso. */
@TestConfiguration
public class ApoioNotificacao {

    @Bean
    @Primary
    public RelogioAjustavel relogioAjustavel() {
        return new RelogioAjustavel();
    }

    @Bean
    @Primary
    public EnviadorFalso enviadorFalso() {
        return new EnviadorFalso();
    }

    /** Relógio de Brasília que o teste coloca na hora que quiser. */
    public static class RelogioAjustavel extends Clock {
        private Instant agora = Instant.parse("2026-11-20T15:00:00Z");
        private final ZoneId zona = ZoneId.of("America/Sao_Paulo");

        public void ajustar(String instante) {
            agora = Instant.parse(instante);
        }

        @Override public ZoneId getZone() { return zona; }
        @Override public Clock withZone(ZoneId z) { return Clock.fixed(agora, z); }
        @Override public Instant instant() { return agora; }
    }

    /** Guarda as notificações em vez de mandar para os celulares. */
    public static class EnviadorFalso implements Enviador {
        public final List<Notificacao> enviadas = new ArrayList<>();

        @Override
        public void enviarParaTodos(Notificacao notificacao) {
            enviadas.add(notificacao);
        }
    }
}
