package br.com.caderninho.painel;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Um cliente em "Pagaram uma parte": já deu algum dinheiro, ainda deve, mas nada está vencido. */
public record LinhaParcial(Long clienteId, String nome, BigDecimal falta, LocalDate proximaCobranca) {
}
