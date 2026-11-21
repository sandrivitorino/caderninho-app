package br.com.caderninho.lancamento;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Uma venda fiado: o cliente levou e combinou pagar até a data de cobrança. */
@Entity
public class VendaFiado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Guardamos só o id do cliente (e não o objeto), para manter as consultas simples. */
    private Long clienteId;

    private BigDecimal valor;
    private String descricao;
    private LocalDate dataCompra;
    private LocalDate dataCobranca;

    /** Código único de cada envio do formulário: impede venda duplicada por toque duplo. */
    private String chaveEnvio;

    /** Dívida que veio do caderno de papel: conta como a mais antiga do cliente. */
    private boolean doCaderno;

    private Instant criadoEm;
    private Instant excluidoEm;

    protected VendaFiado() {
    }

    public VendaFiado(Long clienteId, BigDecimal valor, String descricao,
                      LocalDate dataCompra, LocalDate dataCobranca, String chaveEnvio) {
        this.clienteId = clienteId;
        this.valor = valor;
        this.descricao = descricao;
        this.dataCompra = dataCompra;
        this.dataCobranca = dataCobranca;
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
        dados.put("descricao", descricao);
        dados.put("dataCompra", dataCompra);
        dados.put("dataCobranca", dataCobranca);
        dados.put("doCaderno", doCaderno);
        return dados;
    }

    /** Marca como dívida trazida do caderno de papel. */
    public void marcarDoCaderno() {
        this.doCaderno = true;
    }

    public boolean isDoCaderno() {
        return doCaderno;
    }

    /**
     * Nome para o cliente ver (mensagem e extrato): só o que ele levou, sem "Do caderno".
     * Sem descrição: "Compra anterior" (dívida do caderno) ou {@code padrao}.
     */
    public String tituloParaCliente(String padrao) {
        if (descricao != null) {
            return descricao;
        }
        return doCaderno ? "Compra anterior" : padrao;
    }

    /** Nome para mostrar a ela: "Do caderno: picanha", "Do caderno", a descrição ou, sem descrição, {@code padrao}. */
    public String titulo(String padrao) {
        if (doCaderno) {
            return descricao == null ? "Do caderno" : "Do caderno: " + descricao;
        }
        return descricao == null ? padrao : descricao;
    }

    public boolean isExcluida() {
        return excluidoEm != null;
    }

    public Long getId() { return id; }
    public Long getClienteId() { return clienteId; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public LocalDate getDataCompra() { return dataCompra; }
    public void setDataCompra(LocalDate dataCompra) { this.dataCompra = dataCompra; }
    public LocalDate getDataCobranca() { return dataCobranca; }
    public void setDataCobranca(LocalDate dataCobranca) { this.dataCobranca = dataCobranca; }
    public String getChaveEnvio() { return chaveEnvio; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExcluidoEm() { return excluidoEm; }
    public void setExcluidoEm(Instant excluidoEm) { this.excluidoEm = excluidoEm; }
}
