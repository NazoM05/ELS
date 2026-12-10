// Barra de filtros das listas do painel, com o mesmo visual dos filtros da home: menus .filtro-drop (opções de
// rádio), busca, etiquetas removíveis, "Limpar filtros", contagem e paginação da lista, sem recarregar a página.
// Abrir um menu por vez e fechar ao clicar fora ou com Esc fica com o jshome.js (vale para todo .filtro-drop).
// O estado vai para o endereço (?etapa=PAGO&q=ana&pagina=2): voltar de um pedido mostra a lista como estava.
//
// AdminFiltros({ barra, nomes: ['pedido', 'pedidos'], linhas, aceita, antes, paginacao, vazio, porPagina })
//   linhas()      -> linhas que podem aparecer (a busca usa data-busca de cada uma, ou o texto dela)
//   aceita(l, v)  -> a linha passa nos menus? v = { termo, <name do rádio>: valor, ... }
//   antes(v)      -> chamado antes de filtrar (ex.: trocar a tabela de ativos/inativos)
// Sem "linhas", passe aoMudar(v) e devolva quantos itens ficaram visíveis (quadro de separação).
(function () {
    function normalizar(t) {
        return String(t || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').trim();
    }
    function rotulo(input) { return input.closest('label').querySelector('span').textContent.trim(); }

    window.AdminFiltros = function (o) {
        var barra = o.barra;
        var busca = barra.querySelector('input[type="search"]');
        var menus = Array.prototype.slice.call(barra.querySelectorAll('details.filtro-drop'));
        var tags = barra.querySelector('[data-tags]');
        var limpar = barra.querySelector('[data-limpar]');
        var resultado = barra.querySelector('[data-resultado]');
        var porPagina = o.porPagina || 20;
        var endereco = new URLSearchParams(window.location.search);
        var pagina = Math.max(1, parseInt(endereco.get('pagina'), 10) || 1);

        function padrao(m) { return m.dataset.padrao || ''; }
        function nome(m) { return m.querySelector('input').name; }
        function marcado(m) { return m.querySelector('input:checked') || m.querySelector('input'); }
        function marcar(m, valor) {
            var alvo = Array.prototype.find.call(m.querySelectorAll('input'), function (i) { return i.value === valor; });
            if (alvo) alvo.checked = true;
        }

        // Estado inicial: o que veio no endereço (valor desconhecido é ignorado e fica o padrão)
        menus.forEach(function (m) { marcar(m, endereco.has(nome(m)) ? endereco.get(nome(m)) : padrao(m)); });
        if (busca && endereco.has('q')) busca.value = endereco.get('q');

        function valores() {
            var v = { termo: busca ? normalizar(busca.value) : '' };
            menus.forEach(function (m) { v[nome(m)] = marcado(m).value; });
            return v;
        }

        function desenharEtiquetas() {
            var algum = !!(busca && busca.value.trim());
            tags.textContent = '';
            menus.forEach(function (m) {
                var i = marcado(m), ativo = i.value !== padrao(m);
                m.querySelector('summary small').textContent = rotulo(i);
                m.classList.toggle('ativo', ativo);
                if (!ativo) return;
                algum = true;
                var b = document.createElement('button');
                b.type = 'button';
                b.className = 'filtro-tag';
                b.setAttribute('aria-label', 'Remover filtro ' + rotulo(i));
                var s = document.createElement('span');
                s.textContent = rotulo(i);
                var x = document.createElement('b');
                x.setAttribute('aria-hidden', 'true');
                x.textContent = '×';
                b.append(s, x);
                b.addEventListener('click', function () { marcar(m, padrao(m)); atualizar(); });
                tags.appendChild(b);
            });
            if (limpar) limpar.hidden = !algum;
        }

        function gravarEndereco() {
            var q = new URLSearchParams();
            menus.forEach(function (m) { if (marcado(m).value !== padrao(m)) q.set(nome(m), marcado(m).value); });
            if (busca && busca.value.trim()) q.set('q', busca.value.trim());
            if (pagina > 1) q.set('pagina', pagina);
            var s = q.toString();
            history.replaceState(history.state, '', window.location.pathname + (s ? '?' + s : ''));
        }

        function item(tag, classe, texto) {
            var el = document.createElement(tag);
            el.className = classe;
            el.textContent = texto;
            return el;
        }
        function irPara(p) {
            pagina = p;
            mostrar();
            barra.scrollIntoView({ block: 'start', behavior: 'smooth' });
        }
        function botao(texto, p, classe, aria) {
            var b = item('button', classe, texto);
            b.type = 'button';
            b.setAttribute('aria-label', aria);
            b.addEventListener('click', function () { irPara(p); });
            return b;
        }
        // Mesmo desenho da paginação da home: setas, primeira, última e vizinhas da atual, reticências no meio
        function desenharPaginacao(paginas) {
            var nav = o.paginacao;
            if (!nav) return;
            nav.textContent = '';
            nav.hidden = paginas < 2;
            if (paginas < 2) return;
            if (pagina > 1) nav.appendChild(botao('‹ Anterior', pagina - 1, 'paginacao-item paginacao-seta', 'Página anterior'));
            else nav.appendChild(item('span', 'paginacao-item paginacao-seta desativado', '‹ Anterior')).setAttribute('aria-disabled', 'true');
            var reticencias = false;
            for (var p = 1; p <= paginas; p++) {
                if (p !== 1 && p !== paginas && Math.abs(p - pagina) > 1) {
                    if (!reticencias) nav.appendChild(item('span', 'paginacao-reticencias', '…')).setAttribute('aria-hidden', 'true');
                    reticencias = true;
                    continue;
                }
                reticencias = false;
                if (p === pagina) {
                    var atual = nav.appendChild(item('span', 'paginacao-item atual', String(p)));
                    atual.setAttribute('aria-current', 'page');
                    atual.setAttribute('aria-label', 'Página ' + p + ', página atual');
                } else {
                    nav.appendChild(botao(String(p), p, 'paginacao-item', 'Ir para a página ' + p));
                }
            }
            if (pagina < paginas) nav.appendChild(botao('Próxima ›', pagina + 1, 'paginacao-item paginacao-seta', 'Próxima página'));
            else nav.appendChild(item('span', 'paginacao-item paginacao-seta desativado', 'Próxima ›')).setAttribute('aria-disabled', 'true');
            nav.appendChild(item('p', 'paginacao-resumo', 'Página ' + pagina + ' de ' + paginas));
        }

        function filtrarLinhas(v) {
            var todas = o.linhas();
            var certas = todas.filter(function (l) {
                return (!v.termo || normalizar(l.dataset.busca || l.textContent).indexOf(v.termo) !== -1)
                    && (!o.aceita || o.aceita(l, v));
            });
            var paginas = Math.max(1, Math.ceil(certas.length / porPagina));
            pagina = Math.min(pagina, paginas);
            var inicio = (pagina - 1) * porPagina;
            todas.forEach(function (l) { l.hidden = true; });
            certas.slice(inicio, inicio + porPagina).forEach(function (l) { l.hidden = false; });
            desenharPaginacao(paginas);
            if (o.vazio) {
                o.vazio.hidden = !(todas.length > 0 && certas.length === 0);
                o.vazio.textContent = 'Nenhum ' + o.nomes[0] + ' encontrado com esses filtros.';
            }
            return certas.length;
        }

        // Lista, contagem e endereço; sem mexer nas etiquetas (o quadro de separação chama a cada atualização)
        function mostrar() {
            var v = valores();
            if (o.antes) o.antes(v);
            var total = o.linhas ? filtrarLinhas(v) : o.aoMudar(v);
            resultado.textContent = total + ' ' + (total === 1 ? o.nomes[0] : o.nomes[1]);
            gravarEndereco();
        }
        function atualizar() {
            pagina = 1;
            desenharEtiquetas();
            mostrar();
        }

        menus.forEach(function (m) { m.addEventListener('change', atualizar); });
        if (busca) busca.addEventListener('input', atualizar);
        if (limpar) {
            limpar.addEventListener('click', function () {
                menus.forEach(function (m) { marcar(m, padrao(m)); });
                if (busca) busca.value = '';
                atualizar();
                if (busca) busca.focus();
            });
        }

        desenharEtiquetas();
        mostrar();
        return { mostrar: mostrar, valores: valores };
    };
})();
