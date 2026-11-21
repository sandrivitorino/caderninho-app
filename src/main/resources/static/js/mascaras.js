// Máscaras dos formulários: WhatsApp "(73) 98123-5678" e valores em R$ "1.200,00".
// Só ajudam a digitar; quem garante a regra é o servidor (TelefoneWhatsApp e ValorParser).
// Uso: <input data-mascara="telefone"> ou <input data-mascara="dinheiro">.
(function () {
  function digitos(texto) {
    return String(texto == null ? '' : texto).replace(/\D/g, '');
  }

  // Só os números do telefone, sem o 55 do Brasil e no máximo 11.
  function numerosTelefone(texto) {
    let d = digitos(texto);
    if (d.length > 11 && d.startsWith('55')) {
      d = d.slice(2);
    }
    return d.slice(0, 11);
  }

  function formatarTelefone(d) {
    if (d.length === 0) return '';
    if (d.length <= 2) return '(' + d;
    const ddd = '(' + d.slice(0, 2) + ') ';
    if (d.length <= 6) return ddd + d.slice(2);
    if (d.length === 10) return ddd + d.slice(2, 6) + '-' + d.slice(6); // fixo ou celular antigo
    if (d.length <= 7) return ddd + d.slice(2);
    return ddd + d.slice(2, 7) + '-' + d.slice(7);
  }

  /** Enquanto digita: "73981235678" -> "(73) 98123-5678". */
  function telefone(texto) {
    return formatarTelefone(numerosTelefone(texto));
  }

  /** Ao sair do campo: celular antigo sem o 9 ganha o 9 ("(73) 8123-5678" -> "(73) 98123-5678"). */
  function telefoneFinal(texto) {
    let d = numerosTelefone(texto);
    if (d.length === 10 && d[2] >= '6') {
      d = d.slice(0, 2) + '9' + d.slice(2);
    }
    return formatarTelefone(d);
  }

  /**
   * Enquanto digita: "1200" -> "1.200", "1200,5" -> "1.200,5".
   * pontoViraVirgula: ela acabou de digitar "." (teclado sem vírgula) e quis dizer centavos.
   */
  function dinheiroDigitando(texto, pontoViraVirgula) {
    let t = String(texto == null ? '' : texto);
    if (pontoViraVirgula && !t.includes(',')) {
      const i = t.lastIndexOf('.');
      if (i >= 0) t = t.slice(0, i) + ',' + t.slice(i + 1);
    }
    t = t.replace(/[^\d,]/g, '');
    const virgula = t.indexOf(',');
    let inteiro = virgula >= 0 ? t.slice(0, virgula) : t;
    const centavos = virgula >= 0 ? t.slice(virgula + 1).replace(/,/g, '').slice(0, 2) : null;
    inteiro = inteiro.replace(/^0+(?=\d)/, '');
    if (inteiro === '' && centavos !== null) inteiro = '0';
    inteiro = inteiro.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return centavos === null ? inteiro : inteiro + ',' + centavos;
  }

  /** Ao sair do campo: completa os centavos ("1.200" -> "1.200,00"). */
  function dinheiroFinal(texto) {
    const t = dinheiroDigitando(texto, false);
    if (t === '') return '';
    const virgula = t.indexOf(',');
    if (virgula < 0) return t + ',00';
    return t + '0'.repeat(2 - (t.length - virgula - 1));
  }

  const Mascaras = { telefone, telefoneFinal, dinheiroDigitando, dinheiroFinal };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = Mascaras; // nos testes (Node)
    return;
  }

  // No navegador: um "ouvinte" só, no documento inteiro, para valer também nas linhas criadas por "+ adicionar item".
  document.addEventListener('input', (evento) => {
    const campo = evento.target;
    const tipo = campo.dataset && campo.dataset.mascara;
    if (tipo === 'telefone') {
      campo.value = telefone(campo.value);
    } else if (tipo === 'dinheiro') {
      const colouComPonto = evento.inputType === 'insertFromPaste'
        && !campo.value.includes(',') && /\.\d{1,2}$/.test(campo.value);
      campo.value = dinheiroDigitando(campo.value, evento.data === '.' || colouComPonto);
    }
  });
  document.addEventListener('focusout', (evento) => {
    const campo = evento.target;
    const tipo = campo.dataset && campo.dataset.mascara;
    if (tipo === 'telefone') {
      campo.value = telefoneFinal(campo.value);
    } else if (tipo === 'dinheiro') {
      campo.value = dinheiroFinal(campo.value);
    }
  });
  window.Mascaras = Mascaras;
})();
