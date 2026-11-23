package br.com.caderninho.configuracao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Configurações do açougue. Existe uma linha só, com id = 1 (criada pela migração V2). */
@Entity
public class Configuracao {

    public static final long ID_UNICO = 1L;

    @Id
    private Long id;

    private String chavePix;

    @Column(columnDefinition = "TEXT")
    private String modeloMensagem;

    /** Mensagem para quem já pagou uma parte e ainda deve. */
    @Column(columnDefinition = "TEXT")
    private String modeloMensagemParcial;

    private int horaNotificacao;

    protected Configuracao() {
    }

    public Long getId() { return id; }
    public String getChavePix() { return chavePix; }
    public void setChavePix(String chavePix) { this.chavePix = chavePix; }
    public String getModeloMensagem() { return modeloMensagem; }
    public void setModeloMensagem(String modeloMensagem) { this.modeloMensagem = modeloMensagem; }
    public String getModeloMensagemParcial() { return modeloMensagemParcial; }
    public void setModeloMensagemParcial(String modelo) { this.modeloMensagemParcial = modelo; }
    public int getHoraNotificacao() { return horaNotificacao; }
    public void setHoraNotificacao(int horaNotificacao) { this.horaNotificacao = horaNotificacao; }
}
