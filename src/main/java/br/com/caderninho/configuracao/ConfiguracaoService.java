package br.com.caderninho.configuracao;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lê e grava as configurações (chave Pix e modelos de mensagem). */
@Service
@Transactional
public class ConfiguracaoService {

    private final ConfiguracaoRepository repositorio;

    public ConfiguracaoService(ConfiguracaoRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public Configuracao obter() {
        return repositorio.findById(Configuracao.ID_UNICO)
                .orElseThrow(() -> new IllegalStateException("Linha de configuração não existe (migração V2)"));
    }

    public Configuracao salvar(String chavePix, String modeloMensagem) {
        return salvar(chavePix, modeloMensagem, null);
    }

    /** Igual ao anterior, com a mensagem para quem já pagou uma parte (em branco = mantém a atual). */
    public Configuracao salvar(String chavePix, String modeloMensagem, String modeloMensagemParcial) {
        if (modeloMensagem == null || modeloMensagem.isBlank()) {
            throw new IllegalArgumentException("Escreva o modelo da mensagem");
        }
        Configuracao configuracao = obter();
        configuracao.setChavePix(chavePix == null || chavePix.isBlank() ? null : chavePix.trim());
        configuracao.setModeloMensagem(modeloMensagem.trim());
        if (modeloMensagemParcial != null && !modeloMensagemParcial.isBlank()) {
            configuracao.setModeloMensagemParcial(modeloMensagemParcial.trim());
        }
        return repositorio.save(configuracao);
    }
}
