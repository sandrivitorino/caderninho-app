package br.com.caderninho.notificacao;

import br.com.caderninho.notificacao.PlanejadorNotificacoes.Devedor;
import br.com.caderninho.saldo.SaldoService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Às 6h, 10h, 14h, 18h e 22h (Brasília) avisa quem vence hoje e ainda não pagou.
 * Cada horário manda no máximo uma vez por dia.
 */
@Component
public class AgendadorNotificacoes {

    public static final List<Integer> HORARIOS = List.of(6, 10, 14, 18, 22);

    private static final Logger log = LoggerFactory.getLogger(AgendadorNotificacoes.class);

    private final SaldoService saldos;
    private final EnvioNotificacaoRepository envios;
    private final Enviador enviador;
    private final Clock relogio;

    public AgendadorNotificacoes(SaldoService saldos, EnvioNotificacaoRepository envios, Enviador enviador,
                                 Clock relogio) {
        this.saldos = saldos;
        this.envios = envios;
        this.enviador = enviador;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 0 6,10,14,18,22 * * *", zone = "America/Sao_Paulo")
    @Transactional
    public void executar() {
        ZonedDateTime agora = ZonedDateTime.now(relogio); // relogio está no fuso de Brasília
        if (!HORARIOS.contains(agora.getHour())) {
            return;
        }
        LocalDate hoje = agora.toLocalDate();
        String tipo = "VENCE_HOJE_%02dH".formatted(agora.getHour());
        if (envios.existsByTipoAndData(tipo, hoje)) {
            return; // este horário já mandou hoje
        }
        List<Devedor> devedores = saldos.resumosDeTodos().entrySet().stream()
                .map(e -> new Devedor(e.getKey().getNome(), e.getValue().valorVenceHoje()))
                .toList();
        PlanejadorNotificacoes.venceHoje(devedores, tipo).ifPresent(notificacao -> {
            // Grava antes de enviar: se algo falhar no meio, preferimos não mandar do que mandar repetido.
            envios.saveAndFlush(new EnvioNotificacao(tipo, hoje));
            log.info("Enviando notificação {}: {}", tipo, notificacao.corpo());
            enviador.enviarParaTodos(notificacao);
        });
    }
}
