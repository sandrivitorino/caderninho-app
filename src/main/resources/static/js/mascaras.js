// Máscaras dos formulários: WhatsApp "(73) 98123-5678" e valores em R$ (estilo app de banco: 2734 -> 27,34).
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
   * Valor como em app de banco: só números, e os dois últimos são os centavos.
   * "2734" -> "27,34", "120000" -> "1.200,00". No máximo 11 números (R$ 999.999.999,99).
   */
  function dinheiro(texto) {
    const d = digitos(texto).replace(/^0+/, '').slice(0, 11);
    if (d === '') return '';
    const completo = d.padStart(3, '0'); // "2" -> "002" = 0,02
    const inteiro = completo.slice(0, -2).replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return inteiro + ',' + completo.slice(-2);
  }

  /**
   * Valor colado de outro lugar, escrito em reais: "85" -> "85,00", "85,5" -> "85,50", "85.50" -> "85,50".
   * (Diferente de digitar, aqui "85" quer dizer oitenta e cinco reais.)
   */
  function dinheiroColado(texto) {
    const t = String(texto == null ? '' : texto).replace(/[^\d.,]/g, '');
    let inteiro;
    let centavos = '00';
    const virgula = t.lastIndexOf(',');
    if (virgula >= 0) {
      inteiro = t.slice(0, virgula);
      centavos = t.slice(virgula + 1);
    } else if (/\.\d{1,2}$/.test(t)) {
      const ponto = t.lastIndexOf('.');
      inteiro = t.slice(0, ponto);
      centavos = t.slice(ponto + 1);
    } else {
      inteiro = t;
    }
    return dinheiro(digitos(inteiro) + (digitos(centavos) + '00').slice(0, 2));
  }

  /** Soma valores já formatados ("27,34" + "120,00" -> "147,34"), sem erro de arredondamento (conta em centavos). */
  function somar(valores) {
    const centavos = valores.reduce((total, v) => total + Number(digitos(v) || '0'), 0);
    return centavos === 0 ? '' : dinheiro(String(centavos));
  }

  /**
   * Aviso da tela de pagamento: compara o que o cliente deve (saldo) com o que está pagando (valor).
   * "Vai continuar devendo R$ 210,00", "Quita tudo" ou "Fica com crédito de R$ 20,00".
   */
  function restante(saldo, valor) {
    if (digitos(valor) === '') return '';
    const sinal = String(saldo == null ? '' : saldo).trim().startsWith('-') ? -1 : 1;
    const diferenca = sinal * Number(digitos(saldo) || '0') - Number(digitos(valor));
    if (diferenca > 0) return 'Vai continuar devendo R$ ' + dinheiro(String(diferenca));
    if (diferenca === 0) return 'Quita tudo';
    return 'Fica com crédito de R$ ' + dinheiro(String(-diferenca));
  }

  /**
   * Valor do pagamento depois de marcar/desmarcar itens.
   * Só troca pela soma se o campo está vazio ou ainda tem o último valor que o próprio sistema pôs
   * (o saldo sugerido ou uma soma anterior). Valor digitado à mão nunca é sobrescrito.
   */
  function valorAoMarcar(atual, ultimoAutomatico, soma) {
    if (soma === '') return atual;
    return atual === '' || atual === ultimoAutomatico ? soma : atual;
  }

  const Mascaras = { telefone, telefoneFinal, dinheiro, dinheiroColado, somar, restante, valorAoMarcar };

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
      campo.value = evento.inputType === 'insertFromPaste' ? dinheiroColado(campo.value) : dinheiro(campo.value);
    }
  });
  document.addEventListener('focusout', (evento) => {
    const campo = evento.target;
    if (campo.dataset && campo.dataset.mascara === 'telefone') {
      campo.value = telefoneFinal(campo.value);
    }
  });
  window.Mascaras = Mascaras;
})();
