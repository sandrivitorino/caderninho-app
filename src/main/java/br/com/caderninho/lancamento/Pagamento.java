package br.com.caderninho.lancamento;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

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
}
