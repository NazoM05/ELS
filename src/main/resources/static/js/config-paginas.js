/* Configurações > Editar uma página específica: busca nas páginas (abre os grupos que têm resultado). */
(function () {
    var campo = document.getElementById('filtroPaginas');
    if (!campo) { return; }
    function semAcento(t) { return (t || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase(); }
    var grupos = document.querySelectorAll('.config-pgs-grupo');
    var vazio = document.getElementById('filtroPaginasVazio');
    campo.addEventListener('input', function () {
        var q = semAcento(campo.value.trim()), algum = false;
        grupos.forEach(function (g) {
            var achou = false;
            g.querySelectorAll('li').forEach(function (li) {
                var ok = !q || semAcento(li.textContent).indexOf(q) >= 0;
                li.hidden = !ok;
                if (ok) { achou = true; }
            });
            g.hidden = !achou;
            if (q && achou) { g.open = true; }
            if (achou) { algum = true; }
        });
        vazio.hidden = algum;
    });
    campo.addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); } });
})();
