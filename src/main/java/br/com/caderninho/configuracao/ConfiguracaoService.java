package br.com.caderninho.configuracao;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lê e grava as configurações (chave Pix, modelo da mensagem, hora da notificação). */
@Service
@Transactional
public class ConfiguracaoService {

    public static final int HORA_MINIMA = 5;
    public static final int HORA_MAXIMA = 22;

    private final ConfiguracaoRepository repositorio;

    public ConfiguracaoService(ConfiguracaoRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public Configuracao obter() {
        return repositorio.findById(Configuracao.ID_UNICO)
                .orElseThrow(() -> new IllegalStateException("Linha de configuração não existe (migração V2)"));
    }

    public Configuracao salvar(String chavePix, String modeloMensagem, int horaNotificacao) {
        return salvar(chavePix, modeloMensagem, null, horaNotificacao);
    }

    /** Igual ao anterior, com a mensagem para quem já pagou uma parte (em branco = mantém a atual). */
    public Configuracao salvar(String chavePix, String modeloMensagem, String modeloMensagemParcial,
                               int horaNotificacao) {
        if (modeloMensagem == null || modeloMensagem.isBlank()) {
            throw new IllegalArgumentException("Escreva o modelo da mensagem");
        }
        if (horaNotificacao < HORA_MINIMA || horaNotificacao > HORA_MAXIMA) {
            throw new IllegalArgumentException("A hora da notificação deve ser entre 5h e 22h");
        }
        Configuracao configuracao = obter();
        configuracao.setChavePix(chavePix == null || chavePix.isBlank() ? null : chavePix.trim());
        configuracao.setModeloMensagem(modeloMensagem.trim());
        if (modeloMensagemParcial != null && !modeloMensagemParcial.isBlank()) {
            configuracao.setModeloMensagemParcial(modeloMensagemParcial.trim());
        }
        configuracao.setHoraNotificacao(horaNotificacao);
        return repositorio.save(configuracao);
    }
}
