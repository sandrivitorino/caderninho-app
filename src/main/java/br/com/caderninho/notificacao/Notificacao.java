package br.com.caderninho.notificacao;

/** Uma notificação push. tipo = "VENCE_HOJE_06H" etc. (ou "TESTE"); url = página aberta ao tocar. */
public record Notificacao(String tipo, String titulo, String corpo, String url) {
}
