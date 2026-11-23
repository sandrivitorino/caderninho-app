// Tela de pagamento: ao marcar os itens que o cliente está pagando, o valor vira a soma deles.
// (A conta é do Mascaras.somar, testada em src/test/js/mascaras.test.mjs.)
(function () {
  const campoValor = document.getElementById('valor');
  const caixas = document.querySelectorAll('.itens-pagamento input[type="checkbox"]');
  if (!campoValor || caixas.length === 0 || !window.Mascaras) {
    return;
  }
  caixas.forEach((caixa) => caixa.addEventListener('change', () => {
    const marcados = Array.from(caixas).filter((c) => c.checked).map((c) => c.dataset.valor);
    const soma = window.Mascaras.somar(marcados);
    if (soma !== '') {
      campoValor.value = soma;
    }
  }));
})();
