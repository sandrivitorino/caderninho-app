package br.com.caderninho.extrato;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteRepository;
import br.com.caderninho.lancamento.FormaPagamento;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.PagamentoRepository;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.lancamento.VendaFiadoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extrato geral do açougue: vendas fiado e pagamentos de todos os clientes num período.
 * A dívida trazida do caderno de papel não entra: foi a passagem do papel, não uma venda do período.
 */
@Service
@Transactional(readOnly = true)
public class ExtratoGeralService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final VendaFiadoRepository vendas;
    private final PagamentoRepository pagamentos;
    private final ClienteRepository clientes;
    private final Clock relogio;

    public ExtratoGeralService(VendaFiadoRepository vendas, PagamentoRepository pagamentos,
                               ClienteRepository clientes, Clock relogio) {
        this.vendas = vendas;
        this.pagamentos = pagamentos;
        this.clientes = clientes;
        this.relogio = relogio;
    }

    public ExtratoGeral montar(Periodo periodo) {
        LocalDate hoje = LocalDate.now(relogio);
        LocalDate inicio = periodo.inicio(hoje);
        LocalDate fim = periodo.fim(hoje);

        List<VendaFiado> vendasDoPeriodo =
                vendas.findByDataCompraBetweenAndExcluidoEmIsNullAndDoCadernoFalse(inicio, fim);
        List<Pagamento> pagamentosDoPeriodo = pagamentos.findByDataBetweenAndExcluidoEmIsNull(inicio, fim);

        Set<Long> ids = new HashSet<>();
        vendasDoPeriodo.forEach(v -> ids.add(v.getClienteId()));
        pagamentosDoPeriodo.forEach(p -> ids.add(p.getClienteId()));
        Map<Long, String> nomes = clientes.findAllById(ids).stream()
                .collect(Collectors.toMap(Cliente::getId, Cliente::getNome));

        List<LinhaExtrato> linhas = new ArrayList<>();
        for (VendaFiado v : vendasDoPeriodo) {
            linhas.add(new LinhaExtrato(v.getDataCompra(), v.getClienteId(), nomes.get(v.getClienteId()),
                    v.titulo("Venda fiado"), true, v.getValor(), v.getCriadoEm()));
        }
        Map<FormaPagamento, BigDecimal> porForma = new EnumMap<>(FormaPagamento.class);
        for (Pagamento p : pagamentosDoPeriodo) {
            linhas.add(new LinhaExtrato(p.getData(), p.getClienteId(), nomes.get(p.getClienteId()),
                    "Pagamento (" + p.getForma().getRotulo() + ")", false, p.getValor(), p.getCriadoEm()));
            porForma.merge(p.getForma(), p.getValor(), BigDecimal::add);
        }

        // Mais recente primeiro; no mesmo dia, o último lançado primeiro.
        linhas.sort(Comparator.comparing(LinhaExtrato::data)
                .thenComparing(LinhaExtrato::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()))
                .reversed());
        Map<LocalDate, List<LinhaExtrato>> dias = new LinkedHashMap<>();
        linhas.forEach(l -> dias.computeIfAbsent(l.data(), d -> new ArrayList<>()).add(l));

        return new ExtratoGeral(periodo, inicio, fim,
                somar(vendasDoPeriodo.stream().map(VendaFiado::getValor).toList()),
                somar(pagamentosDoPeriodo.stream().map(Pagamento::getValor).toList()),
                porForma, dias);
    }

    private static BigDecimal somar(List<BigDecimal> valores) {
        return valores.stream().reduce(ZERO, BigDecimal::add);
    }
}
