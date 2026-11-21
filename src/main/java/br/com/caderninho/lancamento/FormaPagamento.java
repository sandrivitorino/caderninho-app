package br.com.caderninho.lancamento;

/** Como o cliente pagou. */
public enum FormaPagamento {
    DINHEIRO("Dinheiro"),
    PIX("Pix"),
    OUTRO("Outro");

    private final String rotulo;

    FormaPagamento(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Nome para mostrar na tela. */
    public String getRotulo() {
        return rotulo;
    }
}
