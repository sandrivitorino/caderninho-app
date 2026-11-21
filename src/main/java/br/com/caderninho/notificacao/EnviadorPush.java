package br.com.caderninho.notificacao;

import java.security.Security;
import java.util.LinkedHashMap;
import java.util.Map;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Envio de verdade, pelo protocolo Web Push com chaves VAPID.
 * A mensagem vai criptografada para o serviço de push do navegador (ex.: Google), que entrega no celular.
 */
@Component
public class EnviadorPush implements Enviador {

    private static final Logger log = LoggerFactory.getLogger(EnviadorPush.class);

    private final InscricaoPushRepository inscricoes;
    private final ObjectMapper json;
    private final String chavePublica;
    private final String chavePrivada;
    private final String assunto;
    private PushService servico;

    public EnviadorPush(InscricaoPushRepository inscricoes, ObjectMapper json,
                        @Value("${caderninho.vapid.public-key:}") String chavePublica,
                        @Value("${caderninho.vapid.private-key:}") String chavePrivada,
                        @Value("${caderninho.vapid.subject:}") String assunto) {
        this.inscricoes = inscricoes;
        this.json = json;
        this.chavePublica = chavePublica;
        this.chavePrivada = chavePrivada;
        this.assunto = assunto;
    }

    @Override
    public void enviarParaTodos(Notificacao notificacao) {
        PushService push = servico();
        if (push == null) {
            log.warn("Chaves VAPID não configuradas: notificação não enviada ({})", notificacao.corpo());
            return;
        }
        byte[] conteudo = conteudo(notificacao);
        for (InscricaoPush inscricao : inscricoes.findAll()) {
            try {
                HttpResponse resposta = push.send(
                        new Notification(inscricao.getEndpoint(), inscricao.getP256dh(), inscricao.getAuth(), conteudo));
                int status = resposta.getStatusLine().getStatusCode();
                if (status == 404 || status == 410) {
                    // O celular cancelou a inscrição (ou desinstalou): não adianta mais mandar.
                    inscricoes.delete(inscricao);
                    log.info("Inscrição push removida (HTTP {})", status);
                } else if (status >= 400) {
                    log.warn("Falha ao enviar push (HTTP {})", status);
                }
            } catch (Exception erro) {
                log.warn("Erro ao enviar push: {}", erro.getMessage());
            }
        }
    }

    private byte[] conteudo(Notificacao notificacao) {
        Map<String, String> dados = new LinkedHashMap<>();
        dados.put("titulo", notificacao.titulo());
        dados.put("corpo", notificacao.corpo());
        dados.put("url", notificacao.url());
        return json.writeValueAsBytes(dados);
    }

    /** Cria o serviço só quando precisa (e só se as chaves existirem). */
    private synchronized PushService servico() {
        if (servico == null && !chavePublica.isBlank() && !chavePrivada.isBlank()) {
            try {
                if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                    Security.addProvider(new BouncyCastleProvider());
                }
                servico = new PushService(chavePublica, chavePrivada, assunto);
            } catch (Exception erro) {
                log.error("Chaves VAPID inválidas: {}", erro.getMessage());
            }
        }
        return servico;
    }
}
