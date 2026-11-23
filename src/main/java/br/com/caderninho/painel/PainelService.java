package br.com.caderninho.painel;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cobranca.TelefoneWhatsApp;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.PagamentoRepository;
import br.com.caderninho.lancamento.VendaFiadoRepository;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Monta os números da tela "Hoje". */
@Service
@Transactional(readOnly = true)
public class PainelService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final SaldoService saldos;
    private final PagamentoRepository pagamentos;
    private final VendaFiadoRepository vendas;
    private final Clock relogio;

    public PainelService(SaldoService saldos, PagamentoRepository pagamentos, VendaFiadoRepository vendas,
                         Clock relogio) {
        this.saldos = saldos;
        this.pagamentos = pagamentos;
        this.vendas = vendas;
        this.relogio = relogio;
    }

    public Painel montar() {
        LocalDate hoje = LocalDate.now(relogio);
        Map<Cliente, ResumoCliente> resumos = saldos.resumosDeTodos();

        // Dinheiro na rua: só quem deve (saldo positivo). Crédito de cliente não entra.
        BigDecimal dinheiroNaRua = resumos.values().stream()
                .map(ResumoCliente::saldo)
                .filter(saldo -> saldo.signum() > 0)
                .reduce(ZERO, BigDecimal::add);

        YearMonth mes = YearMonth.from(hoje);
        BigDecimal recebidoNoMes = pagamentos
                .findByDataBetweenAndExcluidoEmIsNull(mes.atDay(1), mes.atEndOfMonth()).stream()
                .map(Pagamento::getValor)
                .reduce(ZERO, BigDecimal::add);

        List<LinhaVencido> vencidos = new ArrayList<>();
        resumos.forEach((cliente, resumo) -> {
            if (resumo.valorVencido().signum() > 0) {
                vencidos.add(new LinhaVencido(
                        cliente.getId(),
                        cliente.getNome(),
                        resumo.valorVencido(),
                        ChronoUnit.DAYS.between(resumo.vencimentoMaisAntigo(), hoje),
                        podeCobrar(cliente),
                        cliente.getCobradoEm()));
            }
        });
        // Quem está atrasado há mais tempo aparece primeiro.
        vencidos.sort(Comparator.comparingLong(LinhaVencido::diasAtraso).reversed()
                .thenComparing(LinhaVencido::nome));

        return new Painel(dinheiroNaRua, recebidoNoMes, vencidos, pagaramParte(resumos));
    }

    /**
     * Quem já deu algum dinheiro desde que a dívida atual começou e ainda deve, sem nada vencido
     * (quem tem algo vencido já aparece em "Vencidos").
     */
    private List<LinhaParcial> pagaramParte(Map<Cliente, ResumoCliente> resumos) {
        Map<Long, LocalDate> dataCompra = new HashMap<>();
        vendas.findByExcluidoEmIsNull().forEach(v -> dataCompra.put(v.getId(), v.getDataCompra()));
        Map<Long, List<Pagamento>> pagamentosPorCliente = pagamentos.findByExcluidoEmIsNull().stream()
                .collect(Collectors.groupingBy(Pagamento::getClienteId));

        List<LinhaParcial> linhas = new ArrayList<>();
        resumos.forEach((cliente, resumo) -> {
            if (resumo.saldo().signum() <= 0 || resumo.valorVencido().signum() > 0 || resumo.emAberto().isEmpty()) {
                return;
            }
            // Começo da dívida atual: a compra mais antiga que ainda está em aberto.
            LocalDate inicio = resumo.emAberto().stream()
                    .map(aberto -> dataCompra.get(aberto.vendaId()))
                    .min(Comparator.naturalOrder())
                    .orElseThrow();
            boolean pagouDesdeEntao = pagamentosPorCliente.getOrDefault(cliente.getId(), List.of()).stream()
                    .anyMatch(p -> !p.getData().isBefore(inicio));
            if (pagouDesdeEntao) {
                linhas.add(new LinhaParcial(cliente.getId(), cliente.getNome(), resumo.saldo(),
                        resumo.vencimentoMaisAntigo()));
            }
        });
        linhas.sort(Comparator.comparing(LinhaParcial::proximaCobranca).thenComparing(LinhaParcial::nome));
        return linhas;
    }

    private static boolean podeCobrar(Cliente cliente) {
        return TelefoneWhatsApp.normalizar(cliente.getTelefone()).isPresent();
    }
}
