package br.com.caderninho.seguranca;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Limita tentativas de login por endereço IP: 5 senhas erradas em 15 minutos bloqueiam o endereço
 * por 15 minutos. A contagem é por IP, e não por usuário, para que alguém de fora não consiga
 * bloquear a conta do açougue errando a senha de propósito.
 */
@Component
public class TentativasLogin {

    static final int MAXIMO_DE_ERROS = 5;
    static final Duration JANELA = Duration.ofMinutes(15);
    static final Duration BLOQUEIO = Duration.ofMinutes(15);

    private static final int LIMITE_DE_ENDERECOS = 10_000;

    private record Registro(int erros, Instant primeiroErro, Instant bloqueadoAte) {
    }

    private final Clock relogio;
    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    public TentativasLogin(Clock relogio) {
        this.relogio = relogio;
    }

    public boolean bloqueado(String ip) {
        Registro registro = registros.get(ip);
        return registro != null && registro.bloqueadoAte() != null && agora().isBefore(registro.bloqueadoAte());
    }

    public void falhou(String ip) {
        Instant agora = agora();
        if (registros.size() >= LIMITE_DE_ENDERECOS) {
            removerExpirados(agora);
        }
        registros.compute(ip, (chave, anterior) -> {
            if (anterior == null || expirou(anterior, agora)) {
                return new Registro(1, agora, null);
            }
            int erros = anterior.erros() + 1;
            Instant bloqueadoAte = erros >= MAXIMO_DE_ERROS ? agora.plus(BLOQUEIO) : null;
            return new Registro(erros, anterior.primeiroErro(), bloqueadoAte);
        });
    }

    public void acertou(String ip) {
        registros.remove(ip);
    }

    private boolean expirou(Registro registro, Instant agora) {
        if (registro.bloqueadoAte() != null) {
            return !agora.isBefore(registro.bloqueadoAte());
        }
        return !agora.isBefore(registro.primeiroErro().plus(JANELA));
    }

    private void removerExpirados(Instant agora) {
        registros.entrySet().removeIf(entrada -> expirou(entrada.getValue(), agora));
    }

    private Instant agora() {
        return relogio.instant();
    }
}
