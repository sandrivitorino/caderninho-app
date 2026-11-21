package br.com.caderninho.painel;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cobranca.TelefoneWhatsApp;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.PagamentoRepository;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Monta os números da tela "Hoje". */
@Service
@Transactional(readOnly = true)
public class PainelService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final SaldoService saldos;
    private final PagamentoRepository pagamentos;
    private final Clock relogio;

    public PainelService(SaldoService saldos, PagamentoRepository pagamentos, Clock relogio) {
        this.saldos = saldos;
        this.pagamentos = pagamentos;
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

        return new Painel(dinheiroNaRua, recebidoNoMes, vencidos);
    }

    private static boolean podeCobrar(Cliente cliente) {
        return TelefoneWhatsApp.normalizar(cliente.getTelefone()).isPresent();
    }
}
