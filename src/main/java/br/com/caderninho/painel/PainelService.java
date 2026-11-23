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
                        cliente.getCobradoEm(),
                        hoje.equals(cliente.getCombinadoPara())));
            }
        });
        // Quem está atrasado há mais tempo aparece primeiro.
        vencidos.sort(Comparator.comparingLong(LinhaVencido::diasAtraso).reversed()
                .thenComparing(LinhaVencido::nome));

        return new Painel(dinheiroNaRua, recebidoNoMes, vencidos, vaoPagarDepois(resumos, hoje));
    }

    /**
     * "Vão pagar depois": quem ainda deve, sem nada vencido, e ficou de pagar numa data —
     * porque pagou uma parte desde que a dívida atual começou, ou porque combinou um dia (de hoje em diante).
     * Quem tem algo vencido já aparece em "Vencidos".
     */
    private List<LinhaDepois> vaoPagarDepois(Map<Cliente, ResumoCliente> resumos, LocalDate hoje) {
        Map<Long, LocalDate> dataCompra = new HashMap<>();
        vendas.findByExcluidoEmIsNull().forEach(v -> dataCompra.put(v.getId(), v.getDataCompra()));
        Map<Long, List<Pagamento>> pagamentosPorCliente = pagamentos.findByExcluidoEmIsNull().stream()
                .collect(Collectors.groupingBy(Pagamento::getClienteId));

        List<LinhaDepois> linhas = new ArrayList<>();
        resumos.forEach((cliente, resumo) -> {
            if (resumo.saldo().signum() <= 0 || resumo.valorVencido().signum() > 0 || resumo.emAberto().isEmpty()) {
                return;
            }
            // Começo da dívida atual: a compra mais antiga que ainda está em aberto.
            LocalDate inicio = resumo.emAberto().stream()
                    .map(aberto -> dataCompra.get(aberto.vendaId()))
                    .min(Comparator.naturalOrder())
                    .orElseThrow();
            BigDecimal pago = pagamentosPorCliente.getOrDefault(cliente.getId(), List.of()).stream()
                    .filter(p -> !p.getData().isBefore(inicio))
                    .max(Comparator.comparing(Pagamento::getData)
                            .thenComparing(Pagamento::getCriadoEm, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .map(Pagamento::getValor)
                    .orElse(null);
            LocalDate combinado = cliente.getCombinadoPara();
            LocalDate combinadoValido = combinado != null && !combinado.isBefore(hoje) ? combinado : null;
            if (pago != null || combinadoValido != null) {
                linhas.add(new LinhaDepois(cliente.getId(), cliente.getNome(), resumo.saldo(),
                        resumo.vencimentoMaisAntigo(), pago, combinadoValido));
            }
        });
        linhas.sort(Comparator.comparing(LinhaDepois::proximaCobranca).thenComparing(LinhaDepois::nome));
        return linhas;
    }

    private static boolean podeCobrar(Cliente cliente) {
        return TelefoneWhatsApp.normalizar(cliente.getTelefone()).isPresent();
    }
}
