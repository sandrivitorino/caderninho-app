// Botão "Ativar notificações neste celular" (tela Ajustes).
(function () {
  const botao = document.getElementById('ativar-notificacoes');
  const status = document.getElementById('status-notificacoes');
  if (!botao || !status) {
    return;
  }
  const mostrar = (texto) => { status.textContent = texto; };

  if (!('serviceWorker' in navigator) || !('PushManager' in window) || !('Notification' in window)) {
    mostrar('Este navegador não aceita notificações. No Android, use o Chrome.');
    botao.disabled = true;
    return;
  }

  // A chave VAPID vem em Base64 "URL-safe"; o navegador quer os bytes.
  function paraBytes(base64url) {
    const preenchido = (base64url + '='.repeat((4 - (base64url.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/');
    const texto = atob(preenchido);
    return Uint8Array.from(texto, (c) => c.charCodeAt(0));
  }

  botao.addEventListener('click', async () => {
    botao.disabled = true;
    mostrar('Ativando…');
    try {
      const permissao = await Notification.requestPermission();
      if (permissao !== 'granted') {
        mostrar('As notificações foram bloqueadas. Libere nas configurações do Chrome (cadeado ao lado do endereço).');
        return;
      }
      const chave = (await (await fetch('/push/chave-publica')).text()).trim();
      if (!chave) {
        mostrar('O servidor ainda não está configurado para notificações. Avise o administrador.');
        return;
      }
      const registro = await navigator.serviceWorker.ready;
      let inscricao = await registro.pushManager.getSubscription();
      if (!inscricao) {
        inscricao = await registro.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: paraBytes(chave) });
      }
      // O Spring Security exige o token CSRF em todo POST.
      const token = document.querySelector('meta[name="_csrf"]').content;
      const cabecalho = document.querySelector('meta[name="_csrf_header"]').content;
      const resposta = await fetch('/push/inscrever', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', [cabecalho]: token },
        body: JSON.stringify(inscricao.toJSON()),
      });
      if (!resposta.ok) {
        throw new Error('o servidor respondeu ' + resposta.status);
      }
      mostrar('Notificações ativadas ✔');
    } catch (erro) {
      mostrar('Não foi possível ativar as notificações: ' + erro.message);
    } finally {
      botao.disabled = false;
    }
  });
})();
