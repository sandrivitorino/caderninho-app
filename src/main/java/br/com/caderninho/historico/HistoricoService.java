package br.com.caderninho.historico;

import java.time.Clock;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Registra toda alteração importante (criar, editar, excluir, restaurar) no histórico.
 * É isso que permite ao administrador ver o que mudou e desfazer exclusões.
 */
@Service
public class HistoricoService {

    public static final String CRIOU = "CRIOU";
    public static final String EDITOU = "EDITOU";
    public static final String EXCLUIU = "EXCLUIU";
    public static final String RESTAUROU = "RESTAUROU";

    private final HistoricoRepository repositorio;
    private final ObjectMapper json;
    private final Clock relogio;

    public HistoricoService(HistoricoRepository repositorio, ObjectMapper json, Clock relogio) {
        this.repositorio = repositorio;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional
    public void registrar(String entidade, Long entidadeId, String acao, Object antes, Object depois) {
        repositorio.save(new HistoricoAlteracao(
                entidade, entidadeId, acao, emJson(antes), emJson(depois), usuarioAtual(), relogio.instant()));
    }

    private String emJson(Object dados) {
        return dados == null ? null : json.writeValueAsString(dados);
    }

    private String usuarioAtual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao == null ? "sistema" : autenticacao.getName();
    }
}
