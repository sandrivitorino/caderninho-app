// Tela de login: ao tocar em "Entrar", mostra o boi se desenhando e só envia
// o formulário depois de um tempo mínimo, para dar tempo de ver a animação.
(function () {
    const TEMPO_MINIMO_MS = 1500;
    const form = document.getElementById('form-entrar');
    const tela = document.getElementById('tela-carregando');
    if (!form || !tela) return;

    let enviando = false;
    form.addEventListener('submit', function (evento) {
        if (enviando) return;          // segundo envio (o nosso): deixa passar
        evento.preventDefault();
        enviando = true;
        tela.hidden = false;
        // força o navegador a aplicar o estado inicial antes de animar
        void tela.offsetWidth;
        tela.classList.add('visivel');
        setTimeout(function () { form.submit(); }, TEMPO_MINIMO_MS);
    });

    // Voltando para esta página pelo botão "voltar" do celular, esconde a tela de novo.
    window.addEventListener('pageshow', function () {
        enviando = false;
        tela.classList.remove('visivel');
        tela.hidden = true;
    });
})();
