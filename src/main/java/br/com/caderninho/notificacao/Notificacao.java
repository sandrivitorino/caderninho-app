package br.com.caderninho.notificacao;

/** Uma notificação push. tipo = "DIARIA" ou "SEMANAL" (ou "TESTE"); url = página aberta ao tocar. */
public record Notificacao(String tipo, String titulo, String corpo, String url) {

    public static final String DIARIA = "DIARIA";
    public static final String SEMANAL = "SEMANAL";
}
