// Botão "Cobrar": o WhatsApp abre em outra aba/app (target="_blank") e, no mesmo toque,
// esta aba vai para a pergunta "Você enviou a cobrança?" (endereço em data-confirmar).
// Sem JavaScript, o botão só abre o WhatsApp; ela pode registrar depois pelo "Já cobrei".
document.addEventListener('click', (evento) => {
  const link = evento.target.closest('a[data-confirmar]');
  if (!link) {
    return;
  }
  setTimeout(() => { window.location.href = link.dataset.confirmar; }, 400);
});
