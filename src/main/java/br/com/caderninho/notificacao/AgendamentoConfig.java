package br.com.caderninho.notificacao;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga o @Scheduled. Nos testes fica desligado (caderninho.agendamento.ativo=false). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "caderninho.agendamento.ativo", havingValue = "true", matchIfMissing = true)
public class AgendamentoConfig {
}
