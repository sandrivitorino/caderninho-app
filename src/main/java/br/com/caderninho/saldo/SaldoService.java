package br.com.caderninho.saldo;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteRepository;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.PagamentoRepository;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.lancamento.VendaFiadoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Busca vendas e pagamentos no banco e usa a {@link CalculadoraSaldo} com o "hoje" de Brasília. */
@Service
@Transactional(readOnly = true)
public class SaldoService {

    private final ClienteRepository clientes;
    private final VendaFiadoRepository vendas;
    private final PagamentoRepository pagamentos;
    private final Clock relogio;

    public SaldoService(ClienteRepository clientes, VendaFiadoRepository vendas,
                        PagamentoRepository pagamentos, Clock relogio) {
        this.clientes = clientes;
        this.vendas = vendas;
        this.pagamentos = pagamentos;
        this.relogio = relogio;
    }

    public ResumoCliente resumo(Long clienteId) {
        return CalculadoraSaldo.calcular(
                vendas.findByClienteIdAndExcluidoEmIsNull(clienteId),
                pagamentos.findByClienteIdAndExcluidoEmIsNull(clienteId),
                LocalDate.now(relogio));
    }

    /** Como estaria o cliente sem um certo pagamento (para a tela de editar mostrar o que ele pode quitar). */
    public ResumoCliente resumoSemPagamento(Long clienteId, Long pagamentoId) {
        return CalculadoraSaldo.calcular(
                vendas.findByClienteIdAndExcluidoEmIsNull(clienteId),
                pagamentos.findByClienteIdAndExcluidoEmIsNull(clienteId).stream()
                        .filter(p -> !p.getId().equals(pagamentoId))
                        .toList(),
                LocalDate.now(relogio));
    }

    /** Resumo de todos os clientes ativos, em ordem alfabética. Faz só 3 consultas ao banco. */
    public Map<Cliente, ResumoCliente> resumosDeTodos() {
        LocalDate hoje = LocalDate.now(relogio);
        Map<Long, List<VendaFiado>> vendasPorCliente = vendas.findByExcluidoEmIsNull().stream()
                .collect(Collectors.groupingBy(VendaFiado::getClienteId));
        Map<Long, List<Pagamento>> pagamentosPorCliente = pagamentos.findByExcluidoEmIsNull().stream()
                .collect(Collectors.groupingBy(Pagamento::getClienteId));

        Map<Cliente, ResumoCliente> resumos = new LinkedHashMap<>();
        for (Cliente cliente : clientes.findByExcluidoEmIsNullOrderByNomeAsc()) {
            resumos.put(cliente, CalculadoraSaldo.calcular(
                    vendasPorCliente.getOrDefault(cliente.getId(), List.of()),
                    pagamentosPorCliente.getOrDefault(cliente.getId(), List.of()),
                    hoje));
        }
        return resumos;
    }
}
