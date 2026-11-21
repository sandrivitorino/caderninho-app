package br.com.caderninho.saldo;

import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * O coração do fiado: calcula saldo e o que está vencido.
 *
 * Regra: os pagamentos quitam primeiro as vendas mais antigas (por data da compra).
 * Classe pura (sem Spring nem banco), por isso é fácil de testar.
 */
public final class CalculadoraSaldo {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private CalculadoraSaldo() {
    }

    public static ResumoCliente calcular(List<VendaFiado> vendas, List<Pagamento> pagamentos, LocalDate hoje) {
        BigDecimal totalVendas = somar(vendas.stream().map(VendaFiado::getValor).toList());
        BigDecimal totalPago = somar(pagamentos.stream().map(Pagamento::getValor).toList());

        // A dívida do caderno vem primeiro (é a mais antiga de todas), depois por data da compra.
        List<VendaFiado> maisAntigasPrimeiro = vendas.stream()
                .sorted(Comparator.comparing((VendaFiado v) -> !v.isDoCaderno())
                        .thenComparing(VendaFiado::getDataCompra)
                        .thenComparing(VendaFiado::getId))
                .toList();

        // Vai "gastando" o total pago, venda por venda, da mais antiga para a mais nova.
        BigDecimal pagoDisponivel = totalPago;
        List<VendaEmAberto> emAberto = new ArrayList<>();
        BigDecimal venceHoje = ZERO;
        BigDecimal atrasado = ZERO;
        LocalDate maisAntigo = null;

        for (VendaFiado venda : maisAntigasPrimeiro) {
            BigDecimal abatido = venda.getValor().min(pagoDisponivel);
            pagoDisponivel = pagoDisponivel.subtract(abatido);
            BigDecimal restante = venda.getValor().subtract(abatido);
            if (restante.signum() <= 0) {
                continue; // venda quitada
            }

            LocalDate cobranca = venda.getDataCobranca();
            emAberto.add(new VendaEmAberto(venda.getId(), dinheiro(restante), cobranca));
            if (cobranca.isEqual(hoje)) {
                venceHoje = venceHoje.add(restante);
            } else if (cobranca.isBefore(hoje)) {
                atrasado = atrasado.add(restante);
            }
            if (maisAntigo == null || cobranca.isBefore(maisAntigo)) {
                maisAntigo = cobranca;
            }
        }

        return new ResumoCliente(
                dinheiro(totalVendas.subtract(totalPago)),
                dinheiro(venceHoje.add(atrasado)),
                dinheiro(venceHoje),
                dinheiro(atrasado),
                maisAntigo,
                List.copyOf(emAberto));
    }

    private static BigDecimal somar(List<BigDecimal> valores) {
        return valores.stream().reduce(ZERO, BigDecimal::add);
    }

    /** Garante sempre 2 casas decimais (centavos). */
    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
