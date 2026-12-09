/*
 * Cartões da carteira no checkout: escolher um cartão salvo (ou "usar outro cartão").
 * Só o id do cartão salvo vai no formulário; com um cartão salvo escolhido os campos de cartão novo ficam escondidos e
 * desabilitados, então número, validade e CVV nem são enviados. O servidor confere o dono e a validade de novo.
 */
(() => {
    const bloco = document.querySelector('[data-cartoes-salvos]');
    if (!bloco) return;
    const detalhe = document.getElementById('detalheCartao');
    const campos = detalhe?.querySelector('[data-cartao-campos]');
    const radios = bloco.querySelectorAll('input[name="cartaoSalvoId"]');

    const aplicar = () => {
        const cartaoEscolhido = !!detalhe && !detalhe.hidden; // forma de pagamento "cartão" marcada
        const marcado = bloco.querySelector('input[name="cartaoSalvoId"]:checked')?.value;
        const usarNovo = !marcado || marcado === 'novo';
        radios.forEach((r) => { r.disabled = !cartaoEscolhido || r.dataset.vencido === 'true'; });
        if (campos) {
            campos.hidden = !usarNovo;
            campos.querySelectorAll('input').forEach((i) => { i.disabled = !cartaoEscolhido || !usarNovo; });
        }
        // "Salvar este cartão" só vale para um cartão digitado agora
        const salvar = detalhe?.querySelector('[data-cartao-salvar]');
        if (salvar) {
            salvar.hidden = !usarNovo;
            salvar.querySelectorAll('input').forEach((i) => { i.disabled = !cartaoEscolhido || !usarNovo; });
        }
    };

    radios.forEach((r) => r.addEventListener('change', aplicar));
    window.aplicarCartaoSalvo = aplicar;
    aplicar();
})();
