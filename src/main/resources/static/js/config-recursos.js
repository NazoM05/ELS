/* Configurações > Recursos e acessibilidade: esconde as opções de acessibilidade quando o botão está desligado. */
(function () {
    var botao = document.getElementById('acessBotao');
    var opcoes = document.getElementById('acessOpcoes');
    if (!botao || !opcoes) { return; }
    function sincronizar() { opcoes.hidden = !botao.checked; }
    botao.addEventListener('change', sincronizar);
    sincronizar();
})();
