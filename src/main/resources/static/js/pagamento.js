// Tela de pagamento:
// - ao marcar os itens que o cliente está pagando, o valor vira a soma deles;
// - embaixo do valor, avisa quanto ele vai continuar devendo ("Vai continuar devendo R$ 210,00").
// (As contas são do Mascaras.somar e Mascaras.restante, testadas em src/test/js/mascaras.test.mjs.)
(function () {
  const campoValor = document.getElementById('valor');
  const aviso = document.getElementById('aviso-restante');
  if (!campoValor || !window.Mascaras) {
    return;
  }
  const saldo = campoValor.form.dataset.saldo || '0,00';

  function atualizarAviso() {
    if (aviso) {
      aviso.textContent = window.Mascaras.restante(saldo, campoValor.value);
    }
  }

  const caixas = document.querySelectorAll('.itens-pagamento input[type="checkbox"]');
  caixas.forEach((caixa) => caixa.addEventListener('change', () => {
    const marcados = Array.from(caixas).filter((c) => c.checked).map((c) => c.dataset.valor);
    const soma = window.Mascaras.somar(marcados);
    if (soma !== '') {
      campoValor.value = soma;
    }
    atualizarAviso();
  }));

  // A máscara do valor roda depois deste ouvinte (ela está no documento); por isso esperamos um instante para ler.
  campoValor.addEventListener('input', () => setTimeout(atualizarAviso, 0));
  atualizarAviso();
})();
