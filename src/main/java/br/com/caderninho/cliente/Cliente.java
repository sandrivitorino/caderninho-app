package br.com.caderninho.cliente;

import br.com.caderninho.comum.Texto;
import br.com.caderninho.extrato.TokenExtrato;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Um cliente do fiado: uma "página" do caderninho. */
@Entity
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    /** Nome sem acentos e minúsculo, usado só para a busca. Preenchido automaticamente. */
    private String nomeBusca;

    private String telefone;
    private String observacao;
    private String tokenExtrato;
    private Instant cobradoEm;

    /** Dia que o cliente combinou pagar ("Já cobrei → Vai pagar outro dia"). */
    private LocalDate combinadoPara;
    private Instant criadoEm;
    private Instant excluidoEm;

    /** Construtor vazio exigido pelo JPA. */
    protected Cliente() {
    }

    public Cliente(String nome, String telefone, String observacao) {
        this.nome = nome;
        this.telefone = telefone;
        this.observacao = observacao;
        this.tokenExtrato = TokenExtrato.novo();
    }

    @PrePersist
    @PreUpdate
    void antesDeSalvar() {
        nomeBusca = Texto.normalizar(nome);
        if (criadoEm == null) {
            criadoEm = Instant.now();
        }
    }

    /** Fotografia dos dados, para o histórico de alterações. */
    public Map<String, Object> retrato() {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("nome", nome);
        dados.put("telefone", telefone);
        dados.put("observacao", observacao);
        dados.put("combinadoPara", combinadoPara);
        return dados;
    }

    public boolean isExcluido() {
        return excluidoEm != null;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getNomeBusca() { return nomeBusca; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
    public String getTokenExtrato() { return tokenExtrato; }
    public void setTokenExtrato(String tokenExtrato) { this.tokenExtrato = tokenExtrato; }
    public Instant getCobradoEm() { return cobradoEm; }
    public void setCobradoEm(Instant cobradoEm) { this.cobradoEm = cobradoEm; }
    public LocalDate getCombinadoPara() { return combinadoPara; }
    public void setCombinadoPara(LocalDate combinadoPara) { this.combinadoPara = combinadoPara; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExcluidoEm() { return excluidoEm; }
    public void setExcluidoEm(Instant excluidoEm) { this.excluidoEm = excluidoEm; }

    // Duas instâncias são o mesmo cliente se têm o mesmo id (usado como chave de Map).
    @Override
    public boolean equals(Object outro) {
        return this == outro || (outro instanceof Cliente c && id != null && id.equals(c.id));
    }

    @Override
    public int hashCode() {
        return Cliente.class.hashCode();
    }
}
