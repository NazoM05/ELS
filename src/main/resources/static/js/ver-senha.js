/*
 * Olho "mostrar/ocultar senha" nos campos com data-ver-senha (login e criar conta, issue #214).
 * Ao enviar o formulário o campo volta a ser senha, para o navegador não guardá-lo como texto comum.
 */
(function () {
    var OLHO = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'
        + '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>'
        + '<line class="ver-senha-risco" x1="3" y1="3" x2="21" y2="21"/></svg>';

    document.querySelectorAll('input[data-ver-senha]').forEach(function (input) {
        var caixa = document.createElement('span');
        caixa.className = 'campo-senha';
        input.parentNode.insertBefore(caixa, input);
        caixa.appendChild(input);

        var botao = document.createElement('button');
        botao.type = 'button';
        botao.className = 'ver-senha';
        botao.innerHTML = OLHO;
        caixa.appendChild(botao);

        function mostrar(sim) {
            input.type = sim ? 'text' : 'password';
            botao.setAttribute('aria-pressed', sim ? 'true' : 'false');
            botao.setAttribute('aria-label', sim ? 'Ocultar senha' : 'Mostrar senha');
            botao.title = botao.getAttribute('aria-label');
        }
        mostrar(false);
        botao.addEventListener('click', function () {
            mostrar(input.type === 'password');
            input.focus();
        });
        if (input.form) input.form.addEventListener('submit', function () { mostrar(false); });
    });
})();
