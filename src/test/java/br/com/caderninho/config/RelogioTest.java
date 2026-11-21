package br.com.caderninho.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
class RelogioTest {

    @Autowired
    Clock relogio;

    @Test
    void hojeSegueBrasilia() {
        Clock fixo = Clock.fixed(Instant.parse("2026-11-21T02:30:00Z"), ZoneId.of("America/Sao_Paulo"));
        assertThat(LocalDate.now(fixo)).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(relogio.getZone()).isEqualTo(ZoneId.of("America/Sao_Paulo"));
    }
}
