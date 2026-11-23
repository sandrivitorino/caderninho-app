package br.com.caderninho.lancamento;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/** Um pagamento do cliente. Pode ser parcial. */
@Entity
public class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long clienteId;
    private BigDecimal valor;
    private LocalDate data;

    /** Grava o nome ("PIX"), não a posição, para não quebrar se a ordem do enum mudar. */
    @Enumerated(EnumType.STRING)
    private FormaPagamento forma;

    private String chaveEnvio;
    private Instant criadoEm;
    private Instant excluidoEm;

    /**
     * Vendas que ela marcou como pagas por este pagamento (ids). Vazio = quita as mais antigas primeiro.
     * Fica na tabela pagamento_venda.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "pagamento_venda", joinColumns = @JoinColumn(name = "pagamento_id"))
    @Column(name = "venda_id")
    @BatchSize(size = 100)
    private Set<Long> vendasQuitadas = new HashSet<>();

    protected Pagamento() {
    }

    public Pagamento(Long clienteId, BigDecimal valor, LocalDate data, FormaPagamento forma, String chaveEnvio) {
        this.clienteId = clienteId;
        this.valor = valor;
        this.data = data;
        this.forma = forma;
        this.chaveEnvio = chaveEnvio;
    }

    @PrePersist
    void antesDeSalvar() {
        if (criadoEm == null) {
            criadoEm = Instant.now();
        }
    }

    /** Fotografia dos dados, para o histórico de alterações. */
    public Map<String, Object> retrato() {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("clienteId", clienteId);
        dados.put("valor", valor);
        dados.put("data", data);
        dados.put("forma", forma);
        dados.put("vendasQuitadas", vendasQuitadas.stream().sorted().toList());
        return dados;
    }

    public boolean isExcluido() {
        return excluidoEm != null;
    }

    public Long getId() { return id; }
    public Long getClienteId() { return clienteId; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }
    public FormaPagamento getForma() { return forma; }
    public void setForma(FormaPagamento forma) { this.forma = forma; }
    public String getChaveEnvio() { return chaveEnvio; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExcluidoEm() { return excluidoEm; }
    public void setExcluidoEm(Instant excluidoEm) { this.excluidoEm = excluidoEm; }
    public Set<Long> getVendasQuitadas() { return vendasQuitadas; }

    public void setVendasQuitadas(Set<Long> vendas) {
        this.vendasQuitadas.clear();
        if (vendas != null) {
            this.vendasQuitadas.addAll(vendas);
        }
    }
}
