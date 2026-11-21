package br.com.caderninho.notificacao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Inscrição dos celulares nas notificações e um botão de teste para o administrador. */
@Controller
public class PushController {

    private final InscricaoPushRepository inscricoes;
    private final Enviador enviador;
    private final String chavePublica;

    public PushController(InscricaoPushRepository inscricoes, Enviador enviador,
                          @Value("${caderninho.vapid.public-key:}") String chavePublica) {
        this.inscricoes = inscricoes;
        this.enviador = enviador;
        this.chavePublica = chavePublica;
    }

    /** O JSON que o navegador gera em pushManager.subscribe(): {endpoint, keys: {p256dh, auth}}. */
    public record Inscricao(String endpoint, Chaves keys) {
        public record Chaves(String p256dh, String auth) {
        }
    }

    /** A chave pública VAPID, que o navegador precisa para se inscrever. */
    @GetMapping(value = "/push/chave-publica", produces = "text/plain")
    @ResponseBody
    public String chavePublica() {
        return chavePublica;
    }

    /** Grava a inscrição do celular; se o mesmo celular se inscrever de novo, só atualiza as chaves. */
    @PostMapping("/push/inscrever")
    @Transactional
    public ResponseEntity<Void> inscrever(@RequestBody Inscricao inscricao) {
        if (inscricao.endpoint() == null || inscricao.endpoint().isBlank() || inscricao.keys() == null) {
            return ResponseEntity.badRequest().build();
        }
        inscricoes.findByEndpoint(inscricao.endpoint()).ifPresentOrElse(
                existente -> existente.atualizarChaves(inscricao.keys().p256dh(), inscricao.keys().auth()),
                () -> inscricoes.save(new InscricaoPush(
                        inscricao.endpoint(), inscricao.keys().p256dh(), inscricao.keys().auth())));
        return ResponseEntity.noContent().build();
    }

    /** Só ADMIN (a regra /admin/** está no SegurancaConfig): manda uma notificação de teste. */
    @PostMapping("/admin/testar-notificacao")
    public String testar(RedirectAttributes redirect) {
        enviador.enviarParaTodos(new Notificacao("TESTE", "Açougue", "Teste do Caderninho ✔", "/"));
        redirect.addFlashAttribute("aviso", "Notificação de teste enviada.");
        return "redirect:/configuracoes";
    }
}
