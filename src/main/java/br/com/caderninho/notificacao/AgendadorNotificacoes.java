package br.com.caderninho.notificacao;

import br.com.caderninho.configuracao.ConfiguracaoService;
import br.com.caderninho.saldo.SaldoService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Roda de hora em hora (no fuso de Brasília). Na hora configurada (padrão 8h),
 * planeja as notificações do dia e manda cada uma, no máximo uma vez por dia.
 */
@Component
public class AgendadorNotificacoes {

    private static final Logger log = LoggerFactory.getLogger(AgendadorNotificacoes.class);

    private final SaldoService saldos;
    private final ConfiguracaoService configuracoes;
    private final EnvioNotificacaoRepository envios;
    private final Enviador enviador;
    private final Clock relogio;

    public AgendadorNotificacoes(SaldoService saldos, ConfiguracaoService configuracoes,
                                 EnvioNotificacaoRepository envios, Enviador enviador, Clock relogio) {
        this.saldos = saldos;
        this.configuracoes = configuracoes;
        this.envios = envios;
        this.enviador = enviador;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "America/Sao_Paulo")
    @Transactional
    public void executar() {
        ZonedDateTime agora = ZonedDateTime.now(relogio); // relogio está no fuso de Brasília
        if (agora.getHour() != configuracoes.obter().getHoraNotificacao()) {
            return;
        }
        LocalDate hoje = agora.toLocalDate();
        for (Notificacao notificacao : PlanejadorNotificacoes.planejar(saldos.resumosDeTodos().values(), hoje)) {
            if (envios.existsByTipoAndData(notificacao.tipo(), hoje)) {
                continue; // já mandou hoje
            }
            // Grava antes de enviar: se algo falhar no meio, preferimos não mandar do que mandar repetido.
            envios.saveAndFlush(new EnvioNotificacao(notificacao.tipo(), hoje));
            log.info("Enviando notificação {}: {}", notificacao.tipo(), notificacao.corpo());
            enviador.enviarParaTodos(notificacao);
        }
    }
}
