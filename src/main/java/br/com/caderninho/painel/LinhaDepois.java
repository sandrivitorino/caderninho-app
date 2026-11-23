package br.com.caderninho.painel;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um cliente em "Vão pagar depois": ainda deve, nada vencido, e ficou de pagar numa data.
 *
 * @param pago          último pagamento desde que a dívida atual começou ("pagou R$ 80 · resto dia 28/11"), ou null
 * @param combinadoPara dia que combinou pagar ("combinou pra 30/11"), ou null
 */
public record LinhaDepois(Long clienteId, String nome, BigDecimal falta, LocalDate proximaCobranca,
                          BigDecimal pago, LocalDate combinadoPara) {
}
