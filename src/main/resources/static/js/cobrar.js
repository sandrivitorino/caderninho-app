// Botões que abrem o WhatsApp ("Cobrar" e "Abrir o WhatsApp de novo").
//
// No celular, o link é aberto NO PRÓPRIO TOQUE e na mesma tela: assim o navegador vai direto
// para a conversa no app do WhatsApp, sem a página intermediária com o botão "Abrir app".
// Quando ela sai para o WhatsApp, esta tela já vai para "Você enviou a cobrança?" (data-confirmar).
// Sem JavaScript, o botão segue o link normal (abre o WhatsApp em outra aba).
document.addEventListener('click', async (evento) => {
  const botao = evento.target.closest('a[data-link-whatsapp]');
  if (!botao) {
    return;
  }
  evento.preventDefault();

  let destino = null;
  try {
    const resposta = await fetch(botao.dataset.linkWhatsapp, { credentials: 'same-origin' });
    if (resposta.status === 200) {
      destino = (await resposta.text()).trim();
    }
  } catch (erro) {
    // sem internet ou erro no servidor: segue o caminho normal abaixo
  }
  if (!destino) {
    window.location.href = botao.href; // mostra o aviso (sem WhatsApp, nada a cobrar...)
    return;
  }

  const confirmar = botao.dataset.confirmar;
  if (destino.startsWith('https://')) {
    // Computador: WhatsApp Web em outra aba, e esta tela pergunta se enviou.
    window.open(destino, '_blank', 'noopener');
    if (confirmar) {
      setTimeout(() => { window.location.href = confirmar; }, 400);
    }
    return;
  }

  if (confirmar) {
    let foi = false;
    const irParaConfirmar = () => {
      if (!foi) {
        foi = true;
        window.location.href = confirmar;
      }
    };
    // O WhatsApp abriu por cima: troca esta tela enquanto ela está lá.
    document.addEventListener('visibilitychange', () => { if (document.hidden) irParaConfirmar(); });
    setTimeout(irParaConfirmar, 2500);
  }
  window.location.href = destino; // abre o app do WhatsApp na conversa
});
