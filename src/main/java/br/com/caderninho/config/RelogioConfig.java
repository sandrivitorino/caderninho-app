package br.com.caderninho.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio único da aplicação, sempre no fuso de Brasília.
 * Todo "hoje" do sistema deve ser {@code LocalDate.now(clock)} com este bean,
 * para não depender do fuso do servidor (que costuma ser UTC).
 */
@Configuration
public class RelogioConfig {

    public static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock relogio() {
        return Clock.system(FUSO_BRASILIA);
    }
}
