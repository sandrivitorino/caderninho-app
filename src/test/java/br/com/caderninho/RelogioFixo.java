package br.com.caderninho;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Para testes: "congela" o relógio em sexta, 20/11/2026, meio-dia em Brasília.
 * Use com {@code @Import(RelogioFixo.class)}.
 */
@TestConfiguration
public class RelogioFixo {

    public static final Instant AGORA = Instant.parse("2026-11-20T15:00:00Z");

    @Bean
    @Primary
    public Clock relogioFixo() {
        return Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo"));
    }
}
