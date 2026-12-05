/* Configurações > Frete e entrega: esconde as opções do Melhor Envio quando ele está desligado. */
(function () {
    var liga = document.getElementById('freteLiga');
    var opcoes = document.getElementById('freteOpcoes');
    if (!liga || !opcoes) { return; }
    function sincronizar() { opcoes.hidden = !liga.checked; }
    liga.addEventListener('change', sincronizar);
    sincronizar();
})();
