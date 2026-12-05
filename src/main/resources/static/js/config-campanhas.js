/* Configurações > Campanhas e coleções: prévia ao vivo do banner e da página da coleção,
   conferência do tamanho da imagem e busca na lista de produtos. */
(function () {
    var form = document.getElementById('formCampanha');
    if (!form) { return; }
    function $(id) { return document.getElementById(id); }

    var campos = { nome: $('cNome'), texto: $('cTexto'), botao: $('cBotao'), acento: $('cAcento'), slug: $('cSlug') };
    var arq = $('cImagem'), valida = $('cValida'), banner = $('cpBanner'), fundo = $('cpFundo');
    var imagemAtual = banner.getAttribute('data-imagem') || '';
    var urlTemp = null;
    var slugEditado = !!(campos.slug && campos.slug.value);

    function semAcento(t) { return (t || '').normalize('NFD').replace(/[̀-ͯ]/g, ''); }
    function slugify(t) { return semAcento(t).toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, ''); }

    function titulo(nome) {
        var n = (nome || '').trim().toUpperCase() || 'NOME DA CAMPANHA';
        var i = n.lastIndexOf(' ');
        var h = $('cpTitulo');
        h.textContent = '';
        if (i < 0) {
            var so = document.createElement('span');
            so.textContent = n + '.';
            h.appendChild(so);
            return;
        }
        h.appendChild(document.createTextNode(n.slice(0, i) + ' '));
        var sp = document.createElement('span');
        sp.textContent = n.slice(i + 1) + '.';
        h.appendChild(sp);
    }

    function imagem(url) {
        fundo.style.backgroundImage = url ? 'url("' + url + '")' : '';
        fundo.classList.toggle('cp-sem-imagem', !url);
        $('cpCab').style.backgroundImage = url ? 'url("' + url + '")' : '';
    }

    function produtosMarcados() {
        return Array.prototype.filter.call(document.querySelectorAll('#cProds .camp-prod input'), function (c) { return c.checked; });
    }

    function grade() {
        var g = $('cpGrade');
        g.textContent = '';
        var marcados = produtosMarcados();
        if (!form.getAttribute('data-fixa') || form.getAttribute('data-fixa') === 'false') {
            if (!marcados.length) {
                var vazio = document.createElement('p');
                vazio.className = 'cp-vazio';
                vazio.textContent = 'Marque ao menos um produto para a coleção aparecer.';
                g.appendChild(vazio);
            }
        } else {
            var fixa = document.createElement('p');
            fixa.className = 'cp-vazio';
            fixa.textContent = 'Esta campanha usa uma página que já existe. Os produtos dela não mudam aqui.';
            g.appendChild(fixa);
        }
        marcados.slice(0, 6).forEach(function (c) {
            var rotulo = c.closest('.camp-prod');
            var card = document.createElement('div');
            card.className = 'cp-card';
            var img = rotulo.getAttribute('data-img');
            if (img) {
                var im = document.createElement('img');
                im.src = img; im.alt = ''; im.loading = 'lazy';
                card.appendChild(im);
            }
            var nome = document.createElement('b');
            nome.textContent = rotulo.querySelector('span').textContent;
            card.appendChild(nome);
            g.appendChild(card);
        });
    }

    function atualizar() {
        var nome = campos.nome.value;
        if (campos.slug && !slugEditado) { campos.slug.value = slugify(nome); }
        titulo(nome);
        $('cpFrase').textContent = campos.texto.value;
        $('cpBotao').textContent = (campos.botao.value || 'Ver coleção').toUpperCase() + ' ↗';
        banner.style.setProperty('--cp-acento', campos.acento.value);
        $('cpCab').style.setProperty('--cp-acento', campos.acento.value);
        var slug = campos.slug ? (campos.slug.value || 'sua-campanha') : '';
        $('cpUrl').textContent = campos.slug ? '/colecao/' + slug : 'Página fixa já existente';
        $('cpColTitulo').textContent = nome || 'Nome da campanha';
        $('cpColFrase').textContent = campos.texto.value;
        grade();
    }

    ['nome', 'texto', 'botao', 'acento'].forEach(function (k) { campos[k].addEventListener('input', atualizar); });
    if (campos.slug) {
        campos.slug.addEventListener('input', function () { slugEditado = true; atualizar(); });
    }
    document.getElementById('cProds') && document.getElementById('cProds').addEventListener('change', atualizar);

    // Imagem: mostra na prévia e avisa se o tamanho foge do recomendado
    arq.addEventListener('change', function () {
        var f = arq.files && arq.files[0];
        if (urlTemp) { URL.revokeObjectURL(urlTemp); urlTemp = null; }
        if (!f) {
            valida.className = 'camp-valida';
            valida.textContent = imagemAtual ? 'Sem arquivo novo, a imagem atual é mantida.' : 'Nenhuma imagem escolhida.';
            imagem(imagemAtual);
            return;
        }
        urlTemp = URL.createObjectURL(f);
        var im = new Image();
        im.onload = function () {
            var w = im.naturalWidth, h = im.naturalHeight, kb = Math.round(f.size / 1024), av = [];
            if (w < 1600) { av.push('a largura de ' + w + ' px é pequena (o ideal é 1800 px)'); }
            if (Math.abs(w / h - 3) > 0.25) { av.push('a proporção é ' + (w / h).toFixed(1) + ':1 (o ideal é 3:1) e as bordas serão cortadas'); }
            if (kb > 500) { av.push('o arquivo tem ' + kb + ' KB (o ideal é até 500 KB)'); }
            if (f.size > 2 * 1024 * 1024) { av.push('passa de 2 MB e será recusado'); }
            valida.className = 'camp-valida ' + (av.length ? 'camp-valida-aviso' : 'camp-valida-ok');
            valida.textContent = av.length ? 'Dá para usar, mas ' + av.join('; ') + '.'
                : 'Imagem ótima: ' + w + ' × ' + h + ' px, ' + kb + ' KB.';
            imagem(urlTemp);
        };
        im.onerror = function () {
            valida.className = 'camp-valida camp-valida-aviso';
            valida.textContent = 'Não consegui ler esta imagem. Use JPG, WEBP, PNG ou GIF.';
        };
        im.src = urlTemp;
    });

    // Abas e guias da prévia
    var abas = document.querySelectorAll('[data-aba]');
    abas.forEach(function (b) {
        b.addEventListener('click', function () {
            var banner_ = b.getAttribute('data-aba') === 'banner';
            $('pvBanner').hidden = !banner_;
            $('pvColecao').hidden = banner_;
            abas.forEach(function (o) { o.setAttribute('aria-pressed', String(o === b)); });
        });
    });
    $('cpGuia').addEventListener('change', function () { banner.classList.toggle('cp-guias', $('cpGuia').checked); });

    // Busca na lista de produtos
    var busca = $('cBuscaProd');
    if (busca) {
        busca.addEventListener('input', function () {
            var q = semAcento(busca.value.trim()).toLowerCase();
            document.querySelectorAll('#cProds .camp-prod').forEach(function (l) {
                l.hidden = q && semAcento(l.textContent).toLowerCase().indexOf(q) < 0;
            });
        });
        busca.addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); } });
    }

    imagem(imagemAtual);
    atualizar();
    if (location.search.indexOf('editar=') >= 0) {
        form.scrollIntoView({ block: 'start' });
    }
})();
