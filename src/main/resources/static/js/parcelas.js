/*
 * Seletor de parcelas do cartão (fragments/cartao.html :: parcelas). No checkout o total muda na tela (frete,
 * cupom, cashback): quando o elemento indicado em data-total-de muda, pede ao servidor as opções para o novo valor
 * e mantém as vezes escolhidas, se ainda existirem. O servidor confere as vezes de novo ao cobrar.
 */
(function () {
    'use strict';
    var sel = document.querySelector('select[data-parcelas]');
    if (!sel) return;
    var alvo = document.getElementById(sel.getAttribute('data-total-de') || '');
    if (!alvo || !window.fetch) return;
    var ultimo = '';

    function valorNaTela() {
        // "R$ 1.234,56" -> "1234.56"
        return (alvo.textContent || '').replace(/[^\d,]/g, '').replace(',', '.');
    }

    function atualizar() {
        var v = valorNaTela();
        if (!v || v === ultimo) return;
        ultimo = v;
        var escolhido = sel.value;
        fetch(sel.getAttribute('data-url') + '?valor=' + encodeURIComponent(v), {
            headers: { Accept: 'application/json' }, credentials: 'same-origin'
        }).then(function (r) { return r.ok ? r.json() : null; }).then(function (lista) {
            if (!lista || !lista.length || v !== ultimo) return;
            sel.innerHTML = '';
            lista.forEach(function (o) {
                var op = document.createElement('option');
                op.value = String(o.vezes);
                op.textContent = o.rotulo;
                if (String(o.vezes) === escolhido) op.selected = true;
                sel.appendChild(op);
            });
        }).catch(function () { /* fica com as opções atuais; o servidor confere ao cobrar */ });
    }

    new MutationObserver(atualizar).observe(alvo, { childList: true, characterData: true, subtree: true });
    atualizar();
})();
