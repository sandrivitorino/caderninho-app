package br.com.caderninho.lancamento;

import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.historico.HistoricoService;
import br.com.caderninho.saldo.SaldoService;
import br.com.caderninho.saldo.VendaEmAberto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Registrar, corrigir, excluir e restaurar vendas fiado e pagamentos.
 * Toda operação grava no histórico, e nada é apagado de verdade.
 */
@Service
public class LancamentoService {

    private static final String VENDA = "VendaFiado";
    private static final String PAGAMENTO = "Pagamento";

    private final VendaFiadoRepository vendas;
    private final PagamentoRepository pagamentos;
    private final ClienteService clientes;
    private final SaldoService saldos;
    private final HistoricoService historico;
    private final Clock relogio;
    private final TransactionTemplate transacao;

    public LancamentoService(VendaFiadoRepository vendas, PagamentoRepository pagamentos, ClienteService clientes,
                             SaldoService saldos, HistoricoService historico, Clock relogio,
                             PlatformTransactionManager gerenciadorTransacao) {
        this.vendas = vendas;
        this.pagamentos = pagamentos;
        this.clientes = clientes;
        this.saldos = saldos;
        this.historico = historico;
        this.relogio = relogio;
        this.transacao = new TransactionTemplate(gerenciadorTransacao);
    }

    // ---------- Vendas fiado ----------

    /**
     * Registra uma venda fiado. Se a mesma {@code chaveEnvio} já foi usada (toque duplo em "Salvar"),
     * devolve a venda que já existe em vez de criar outra.
     */
    public VendaFiado registrarVenda(Long clienteId, BigDecimal valor, LocalDate dataCompra,
                                     LocalDate dataCobranca, String descricao, String chaveEnvio) {
        BigDecimal valorOk = valorPositivo(valor);
        if (dataCobranca == null) {
            throw new IllegalArgumentException("Informe a data de cobrança");
        }
        exigirChave(chaveEnvio);

        return semDuplicar(() -> vendas.findByChaveEnvio(chaveEnvio).orElse(null), () -> {
            clientes.obter(clienteId);
            VendaFiado venda = vendas.saveAndFlush(new VendaFiado(clienteId, valorOk, opcional(descricao),
                    dataCompra != null ? dataCompra : hoje(), dataCobranca, chaveEnvio));
            historico.registrar(VENDA, venda.getId(), HistoricoService.CRIOU, null, venda.retrato());
            return venda;
        });
    }

    /**
     * Registra uma dívida que o cliente já tinha no caderno de papel (na migração).
     * Ela é quitada antes das compras lançadas no sistema.
     */
    public VendaFiado registrarDividaCaderno(Long clienteId, BigDecimal valor, LocalDate dataCobranca,
                                             String descricao, String chaveEnvio) {
        BigDecimal valorOk = valorPositivo(valor);
        if (dataCobranca == null) {
            throw new IllegalArgumentException("Informe quando vai pagar o que já deve");
        }
        exigirChave(chaveEnvio);

        return semDuplicar(() -> vendas.findByChaveEnvio(chaveEnvio).orElse(null), () -> {
            clientes.obter(clienteId);
            VendaFiado divida = new VendaFiado(clienteId, valorOk, opcional(descricao), hoje(), dataCobranca, chaveEnvio);
            divida.marcarDoCaderno();
            vendas.saveAndFlush(divida);
            historico.registrar(VENDA, divida.getId(), HistoricoService.CRIOU, null, divida.retrato());
            return divida;
        });
    }

    public VendaFiado editarVenda(Long id, BigDecimal valor, LocalDate dataCompra, LocalDate dataCobranca,
                                  String descricao) {
        BigDecimal valorOk = valorPositivo(valor);
        if (dataCobranca == null) {
            throw new IllegalArgumentException("Informe a data de cobrança");
        }
        return transacao.execute(status -> {
            VendaFiado venda = obterVenda(id);
            Map<String, Object> antes = venda.retrato();
            venda.setValor(valorOk);
            venda.setDataCompra(dataCompra != null ? dataCompra : venda.getDataCompra());
            venda.setDataCobranca(dataCobranca);
            venda.setDescricao(opcional(descricao));
            historico.registrar(VENDA, id, HistoricoService.EDITOU, antes, venda.retrato());
            return venda;
        });
    }

    public void excluirVenda(Long id) {
        transacao.executeWithoutResult(status -> {
            VendaFiado venda = obterVenda(id);
            venda.setExcluidoEm(relogio.instant());
            historico.registrar(VENDA, id, HistoricoService.EXCLUIU, venda.retrato(), null);
        });
    }

    public void restaurarVenda(Long id) {
        transacao.executeWithoutResult(status -> {
            VendaFiado venda = obterVenda(id);
            venda.setExcluidoEm(null);
            historico.registrar(VENDA, id, HistoricoService.RESTAUROU, null, venda.retrato());
        });
    }

    public VendaFiado obterVenda(Long id) {
        return vendas.findById(id).orElseThrow(() -> new NoSuchElementException("Venda não encontrada: " + id));
    }

    // ---------- Pagamentos ----------

    /**
     * Registra um pagamento. Se o valor passar do que o cliente deve e ela ainda não confirmou,
     * lança {@link PagamentoExcedeSaldoException} para a tela perguntar "registrar mesmo assim?".
     */
    public Pagamento registrarPagamento(Long clienteId, BigDecimal valor, LocalDate data, FormaPagamento forma,
                                        String chaveEnvio, boolean confirmouExcedente) {
        return registrarPagamento(clienteId, valor, data, forma, chaveEnvio, confirmouExcedente, Set.of());
    }

    /** Igual ao anterior, dizendo quais vendas (itens) este pagamento quita. Conjunto vazio = mais antigas primeiro. */
    public Pagamento registrarPagamento(Long clienteId, BigDecimal valor, LocalDate data, FormaPagamento forma,
                                        String chaveEnvio, boolean confirmouExcedente, Set<Long> vendasQuitadas) {
        BigDecimal valorOk = valorPositivo(valor);
        exigirChave(chaveEnvio);

        return semDuplicar(() -> pagamentos.findByChaveEnvio(chaveEnvio).orElse(null), () -> {
            clientes.obter(clienteId);
            exigirItensDoCliente(clienteId, vendasQuitadas);
            BigDecimal saldoAtual = saldos.resumo(clienteId).saldo();
            if (valorOk.compareTo(saldoAtual) > 0 && !confirmouExcedente) {
                throw new PagamentoExcedeSaldoException(saldoAtual);
            }
            Pagamento novo = new Pagamento(clienteId, valorOk,
                    data != null ? data : hoje(), forma != null ? forma : FormaPagamento.DINHEIRO, chaveEnvio);
            novo.setVendasQuitadas(vendasQuitadas);
            Pagamento pagamento = pagamentos.saveAndFlush(novo);
            historico.registrar(PAGAMENTO, pagamento.getId(), HistoricoService.CRIOU, null, pagamento.retrato());
            return pagamento;
        });
    }

    public Pagamento editarPagamento(Long id, BigDecimal valor, LocalDate data, FormaPagamento forma) {
        return transacao.execute(status ->
                editarPagamento(id, valor, data, forma, Set.copyOf(obterPagamento(id).getVendasQuitadas())));
    }

    /** Edita o pagamento, inclusive quais itens ele quita. */
    public Pagamento editarPagamento(Long id, BigDecimal valor, LocalDate data, FormaPagamento forma,
                                     Set<Long> vendasQuitadas) {
        BigDecimal valorOk = valorPositivo(valor);
        return transacao.execute(status -> {
            Pagamento pagamento = obterPagamento(id);
            exigirItensDoCliente(pagamento.getClienteId(), vendasQuitadas);
            Map<String, Object> antes = pagamento.retrato();
            pagamento.setValor(valorOk);
            pagamento.setData(data != null ? data : pagamento.getData());
            pagamento.setForma(forma != null ? forma : pagamento.getForma());
            pagamento.setVendasQuitadas(vendasQuitadas);
            historico.registrar(PAGAMENTO, id, HistoricoService.EDITOU, antes, pagamento.retrato());
            return pagamento;
        });
    }

    /**
     * "Cobrar o resto em": os itens que já venceram (ou vencem hoje) e continuam em aberto passam a ter
     * a nova data de cobrança. Compras que ainda não venceram ficam como estão. Devolve quantos mudaram.
     */
    public int remarcarVencidos(Long clienteId, LocalDate novaData) {
        if (novaData == null || novaData.isBefore(hoje())) {
            throw new IllegalArgumentException("Escolha uma data de hoje em diante");
        }
        return transacao.execute(status -> {
            LocalDate hoje = hoje();
            int mudaram = 0;
            for (VendaEmAberto aberto : saldos.resumo(clienteId).emAberto()) {
                if (aberto.dataCobranca().isAfter(hoje)) {
                    continue; // ainda não venceu: mantém o combinado
                }
                VendaFiado venda = obterVenda(aberto.vendaId());
                Map<String, Object> antes = venda.retrato();
                venda.setDataCobranca(novaData);
                historico.registrar(VENDA, venda.getId(), HistoricoService.EDITOU, antes, venda.retrato());
                mudaram++;
            }
            return mudaram;
        });
    }

    /** Os itens marcados num pagamento têm que ser vendas deste mesmo cliente. */
    private void exigirItensDoCliente(Long clienteId, Set<Long> vendasQuitadas) {
        if (vendasQuitadas == null) {
            return;
        }
        for (Long vendaId : vendasQuitadas) {
            VendaFiado venda = vendas.findById(vendaId).orElse(null);
            if (venda == null || !venda.getClienteId().equals(clienteId)) {
                throw new IllegalArgumentException("Item não é deste cliente");
            }
        }
    }

    public void excluirPagamento(Long id) {
        transacao.executeWithoutResult(status -> {
            Pagamento pagamento = obterPagamento(id);
            pagamento.setExcluidoEm(relogio.instant());
            historico.registrar(PAGAMENTO, id, HistoricoService.EXCLUIU, pagamento.retrato(), null);
        });
    }

    public void restaurarPagamento(Long id) {
        transacao.executeWithoutResult(status -> {
            Pagamento pagamento = obterPagamento(id);
            pagamento.setExcluidoEm(null);
            historico.registrar(PAGAMENTO, id, HistoricoService.RESTAUROU, null, pagamento.retrato());
        });
    }

    public Pagamento obterPagamento(Long id) {
        return pagamentos.findById(id).orElseThrow(() -> new NoSuchElementException("Pagamento não encontrado: " + id));
    }

    // ---------- Consultas ----------

    public List<VendaFiado> vendasDoCliente(Long clienteId) {
        return vendas.findByClienteIdAndExcluidoEmIsNull(clienteId);
    }

    public List<Pagamento> pagamentosDoCliente(Long clienteId) {
        return pagamentos.findByClienteIdAndExcluidoEmIsNull(clienteId);
    }

    // ---------- Apoio ----------

    /**
     * Proteção contra toque duplo:
     * 1) se já existe um lançamento com essa chave, devolve ele;
     * 2) senão, cria numa transação própria;
     * 3) se dois toques chegarem ao mesmo tempo, o banco recusa o segundo (chave única)
     *    e devolvemos o que o primeiro gravou.
     */
    private <T> T semDuplicar(Supplier<T> existente, Supplier<T> criar) {
        T jaExiste = existente.get();
        if (jaExiste != null) {
            return jaExiste;
        }
        try {
            return transacao.execute(status -> {
                T dentro = existente.get();
                return dentro != null ? dentro : criar.get();
            });
        } catch (DataIntegrityViolationException corrida) {
            T gravadoPeloOutroToque = existente.get();
            if (gravadoPeloOutroToque == null) {
                throw corrida;
            }
            return gravadoPeloOutroToque;
        }
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    private static BigDecimal valorPositivo(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0) {
            throw new IllegalArgumentException("Valor inválido");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static void exigirChave(String chaveEnvio) {
        if (chaveEnvio == null || chaveEnvio.isBlank()) {
            throw new IllegalArgumentException("Envio sem chave");
        }
    }

    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
