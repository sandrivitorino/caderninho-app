package br.com.caderninho.historico;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** Uma linha do histórico: quem mudou o quê, quando, e como estava antes e depois (em JSON). */
@Entity
public class HistoricoAlteracao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String entidade;
    private Long entidadeId;
    private String acao;

    @Column(columnDefinition = "TEXT")
    private String antes;

    @Column(columnDefinition = "TEXT")
    private String depois;

    private String usuario;
    private Instant quando;

    protected HistoricoAlteracao() {
    }

    public HistoricoAlteracao(String entidade, Long entidadeId, String acao,
                              String antes, String depois, String usuario, Instant quando) {
        this.entidade = entidade;
        this.entidadeId = entidadeId;
        this.acao = acao;
        this.antes = antes;
        this.depois = depois;
        this.usuario = usuario;
        this.quando = quando;
    }

    public Long getId() { return id; }
    public String getEntidade() { return entidade; }
    public Long getEntidadeId() { return entidadeId; }
    public String getAcao() { return acao; }
    public String getAntes() { return antes; }
    public String getDepois() { return depois; }
    public String getUsuario() { return usuario; }
    public Instant getQuando() { return quando; }
}
