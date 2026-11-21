// Botão "+ adicionar item" do cadastro de cliente: acrescenta outra linha de "Já deve do caderno?".
// Sem JavaScript o botão fica escondido e o formulário funciona com as linhas que já existem.
(function () {
  const botao = document.getElementById('adicionar-item');
  if (!botao) {
    return;
  }
  botao.hidden = false;
  botao.addEventListener('click', () => {
    const linhas = document.querySelectorAll('.linha-caderno');
    const nova = linhas[linhas.length - 1].cloneNode(true);
    nova.querySelectorAll('input').forEach((campo) => { campo.value = ''; });
    botao.before(nova);
    nova.querySelector('input').focus();
  });
})();
