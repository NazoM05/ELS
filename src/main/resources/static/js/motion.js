/*
 * Movimento e microinterações da loja (carregado em todas as páginas por fragments/css.html).
 * Só acrescenta efeitos: nenhuma função da loja depende deste arquivo. Com "reduzir movimento" ligado no
 * aparelho, os efeitos visuais não rodam (o CSS também desliga as animações).
 *
 * 1. Pulso ao confirmar: botão de compra e contadores da sacola e dos favoritos.
 * 2. O próprio elemento expande: a foto do card vira a foto da página do produto (View Transitions) e a foto
 *    principal cresce até o visualizador de zoom.
 * 3. Troca de ícone com desfoque: coração, botão de menu e "Adicionado ✓".
 * 4. Elástico na borda: carrossel de Novidades e miniaturas do produto.
 * 7. Fitts / 9. Doherty / 10. Polimento: onda no toque, resposta imediata, peça voando até a sacola.
 */
(function () {
    'use strict';

    var reduzir = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    var painel = function () { return document.body && document.body.classList.contains('admin-ui'); };

    function reiniciarClasse(el, classe) {
        if (!el) return;
        el.classList.remove(classe);
        void el.offsetWidth; // força o navegador a recomeçar a animação
        el.classList.add(classe);
    }

    // ---------- Botão "virar" do card (celular): frente <-> costas. Funciona mesmo com "reduzir movimento". ----------
    document.addEventListener('click', function (e) {
        var b = e.target.closest && e.target.closest('.js-btn-virar');
        if (!b) return;
        e.preventDefault();
        var media = b.parentElement && b.parentElement.querySelector('.produto-media');
        if (!media) return;
        var costas = media.classList.toggle('mostrando-costas');
        b.setAttribute('aria-pressed', costas ? 'true' : 'false');
        b.setAttribute('aria-label', costas ? 'Ver a frente da peça' : 'Ver as costas da peça');
    });

    // ---------- Costas do card: o clip-path em 0% esconde a foto e o "lazy" do navegador nunca a carregava antes do
    // hover (atraso na 1ª passada do mouse). Quando a frente carrega, o card está perto da tela: busca as costas. ----------
    function carregarCostas(frente) {
        var costas = frente.parentNode && frente.parentNode.querySelector('.img-costas[loading="lazy"]');
        if (costas) costas.loading = 'eager';
    }
    document.addEventListener('load', function (e) {
        if (e.target.classList && e.target.classList.contains('img-frente')) carregarCostas(e.target);
    }, true);
    document.querySelectorAll('.img-frente').forEach(function (f) { if (f.complete) carregarCostas(f); });

    // ---------- "Voltar" das páginas de erro: volta no histórico se veio da própria loja; senão o href (a loja) vale ----------
    document.addEventListener('click', function (e) {
        var v = e.target.closest && e.target.closest('.js-voltar');
        if (!v || history.length < 2 || document.referrer.indexOf(location.origin + '/') !== 0) return;
        e.preventDefault();
        history.back();
    });

    // ---------- Onda no ponto do toque (resposta imediata em botões principais) ----------
    var SELETOR_ONDA = '.btn-comprar, .js-add-carrinho, .el-cart-checkout-btn, .paginacao-item, .novidades-seta, .filtro-drop > summary';
    document.addEventListener('pointerdown', function (e) {
        if (reduzir || painel() || e.button > 0) return;
        var alvo = e.target.closest && e.target.closest(SELETOR_ONDA);
        if (!alvo || alvo.disabled) return;
        var r = alvo.getBoundingClientRect();
        var tam = Math.max(r.width, r.height) * 2;
        var onda = document.createElement('span');
        onda.className = 'motion-onda';
        onda.setAttribute('aria-hidden', 'true');
        onda.style.width = onda.style.height = tam + 'px';
        onda.style.left = (e.clientX - r.left - tam / 2) + 'px';
        onda.style.top = (e.clientY - r.top - tam / 2) + 'px';
        alvo.classList.add('motion-onda-pai');
        alvo.appendChild(onda);
        setTimeout(function () { onda.remove(); }, 600);
    }, { passive: true });

    // ---------- Adicionar à sacola: pulso, "Adicionado ✓" e a peça voando até o ícone da sacola ----------
    var ultimoBotaoCompra = null;
    document.addEventListener('click', function (e) {
        var b = e.target.closest && e.target.closest('.js-add-carrinho');
        if (b) ultimoBotaoCompra = b;
    }, true);

    window.addEventListener('carrinho:adicionado', function (e) {
        var botao = ultimoBotaoCompra;
        ultimoBotaoCompra = null;
        reiniciarClasse(document.getElementById('carrinhoQtdTotal'), 'motion-salto');
        if (!botao || reduzir) return;
        reiniciarClasse(botao, 'motion-pulso');
        if (!botao.hasAttribute('data-ir-checkout')) {
            botao.classList.add('motion-feito');
            clearTimeout(botao._motionFeito);
            botao._motionFeito = setTimeout(function () { botao.classList.remove('motion-feito'); }, 1400);
        }
        voarParaSacola(botao, e.detail && e.detail.imagem);
    });

    function voarParaSacola(botao, imagem) {
        var sacola = document.getElementById('btnAbrirCarrinho');
        var origem = document.getElementById('imagemPrincipal') ||
            (botao.closest('.produto-card') && botao.closest('.produto-card').querySelector('.img-frente'));
        if (!sacola || !origem) return;
        var de = origem.getBoundingClientRect();
        var para = sacola.getBoundingClientRect();
        if (!de.width || !para.width) return;
        var voa = document.createElement('img');
        voa.className = 'motion-voa';
        voa.alt = '';
        voa.setAttribute('aria-hidden', 'true');
        voa.src = origem.currentSrc || origem.src || imagem;
        var lado = Math.min(de.width, de.height, 120);
        voa.style.width = voa.style.height = lado + 'px';
        voa.style.left = (de.left + de.width / 2 - lado / 2) + 'px';
        voa.style.top = (de.top + de.height / 2 - lado / 2) + 'px';
        document.body.appendChild(voa);
        var dx = (para.left + para.width / 2) - (de.left + de.width / 2);
        var dy = (para.top + para.height / 2) - (de.top + de.height / 2);
        var anim = voa.animate([
            { transform: 'translate(0, 0) scale(1)', opacity: 1 },
            { transform: 'translate(' + dx * 0.55 + 'px, ' + (dy * 0.55 - 60) + 'px) scale(.55)', opacity: .9, offset: .6 },
            { transform: 'translate(' + dx + 'px, ' + dy + 'px) scale(.12)', opacity: .2 }
        ], { duration: 560, easing: 'cubic-bezier(.45,0,.25,1)' });
        anim.onfinish = function () {
            voa.remove();
            reiniciarClasse(sacola, 'motion-pulso');
        };
    }

    // ---------- Favorito: troca com desfoque, pulso e faíscas; contador do topo salta ----------
    document.addEventListener('click', function (e) {
        var btn = e.target.closest && e.target.closest('.js-btn-favorito');
        if (!btn) return;
        // jshome.js decide se ficou ativo; olhamos o resultado logo depois
        setTimeout(function () {
            reiniciarClasse(document.getElementById('wishlistQtdTotal'), 'motion-salto');
            if (reduzir) return;
            reiniciarClasse(btn, 'motion-troca');
            if (btn.classList.contains('ativo')) faiscas(btn);
        }, 0);
    });

    function faiscas(btn) {
        for (var i = 0; i < 8; i++) {
            var f = document.createElement('span');
            var ang = i / 8 * Math.PI * 2;
            f.className = 'motion-faisca';
            f.setAttribute('aria-hidden', 'true');
            f.style.setProperty('--fx', Math.round(Math.cos(ang) * 24) + 'px');
            f.style.setProperty('--fy', Math.round(Math.sin(ang) * 24) + 'px');
            btn.appendChild(f);
            (function (el) { setTimeout(function () { el.remove(); }, 650); })(f);
        }
    }

    // ---------- Botão de menu: os três pontos viram um X (com desfoque) enquanto o menu está aberto ----------
    function iniciarMenu() {
        var btn = document.getElementById('menuBtn');
        var lateral = document.getElementById('sidebar');
        if (!btn || !lateral || !window.MutationObserver) return;
        var atualizar = function () {
            var aberto = lateral.classList.contains('active');
            btn.classList.toggle('motion-aberto', aberto);
            btn.setAttribute('aria-expanded', aberto ? 'true' : 'false');
        };
        new MutationObserver(atualizar).observe(lateral, { attributes: true, attributeFilter: ['class'] });
        atualizar();
    }

    // ---------- Elástico ao passar da borda (roda do mouse, arrasto com o dedo) ----------
    function elastico(trilho) {
        if (!trilho || trilho._motionElastico) return;
        trilho._motionElastico = true;
        var puxa = 0, solta = null, x0 = null;
        var vertical = getComputedStyle(trilho).flexDirection === 'column' && trilho.scrollHeight > trilho.clientHeight;
        function esticar(delta) {
            var max = trilho.scrollWidth - trilho.clientWidth;
            if (max <= 1) return false;
            var noInicio = trilho.scrollLeft <= 0 && delta < 0;
            var noFim = trilho.scrollLeft >= max - 1 && delta > 0;
            if (!noInicio && !noFim) return false;
            puxa = Math.max(-80, Math.min(80, puxa - delta * 0.35));
            trilho.classList.remove('motion-volta');
            trilho.style.transform = 'translateX(' + puxa + 'px)';
            clearTimeout(solta);
            solta = setTimeout(function () {
                trilho.classList.add('motion-volta');
                trilho.style.transform = '';
                puxa = 0;
            }, 120);
            return true;
        }
        if (vertical) return;
        trilho.addEventListener('wheel', function (e) {
            var d = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : 0;
            if (d && esticar(d)) e.preventDefault();
        }, { passive: false });
        trilho.addEventListener('touchstart', function (e) { x0 = e.touches[0].clientX; }, { passive: true });
        trilho.addEventListener('touchmove', function (e) {
            if (x0 === null) return;
            var x = e.touches[0].clientX;
            esticar(x0 - x);
            x0 = x;
        }, { passive: true });
        trilho.addEventListener('touchend', function () { x0 = null; }, { passive: true });
    }

    function iniciarElasticos(raiz) {
        if (reduzir) return;
        (raiz || document).querySelectorAll('.novidades-trilho, .detalhes-miniaturas').forEach(elastico);
    }

    // ---------- Card → página do produto: a foto do card "vira" a foto da página (navegação com View Transition) ----------
    document.addEventListener('click', function (e) {
        if (reduzir || e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey) return;
        var link = e.target.closest && e.target.closest('.produto-card a[href*="/detalhes/"]');
        if (!link) return;
        document.querySelectorAll('.motion-vt').forEach(function (img) {
            img.style.viewTransitionName = '';
            img.classList.remove('motion-vt');
        });
        var foto = link.closest('.produto-card').querySelector('.img-frente');
        if (foto) {
            foto.style.viewTransitionName = 'produto-foto';
            foto.classList.add('motion-vt');
        }
    });
    // Voltar pelo navegador (página guardada em cache): tira o nome para não repetir a transição na foto errada
    window.addEventListener('pageshow', function () {
        document.querySelectorAll('.motion-vt').forEach(function (img) {
            img.style.viewTransitionName = '';
            img.classList.remove('motion-vt');
        });
    });

    // ---------- Zoom do produto: a foto principal cresce até o visualizador (FLIP) ----------
    function iniciarZoom() {
        var modal = document.getElementById('zoomModal');
        var principal = document.getElementById('imagemPrincipal');
        var zImg = document.getElementById('zoomImg');
        if (!modal || !principal || !zImg || !window.MutationObserver) return;
        new MutationObserver(function () {
            if (modal.hidden || reduzir) return;
            var de = principal.getBoundingClientRect();
            requestAnimationFrame(function () {
                var para = zImg.getBoundingClientRect();
                if (!para.width || !de.width) return;
                var s = Math.min(de.width / para.width, de.height / para.height);
                var dx = (de.left + de.width / 2) - (para.left + para.width / 2);
                var dy = (de.top + de.height / 2) - (para.top + para.height / 2);
                zImg.animate([
                    { transform: 'translate(' + dx + 'px, ' + dy + 'px) scale(' + s + ')', borderRadius: '14px' },
                    { transform: 'none', borderRadius: '0' }
                ], { duration: 320, easing: 'cubic-bezier(.2,.9,.25,1)' });
            });
        }).observe(modal, { attributes: true, attributeFilter: ['hidden'] });
    }

    function iniciar() {
        iniciarMenu();
        iniciarElasticos(document);
        iniciarZoom();
        document.documentElement.classList.add('motion-pronto');
    }
    // A lista do catálogo é trocada sem recarregar (jshome.js): liga o elástico no carrossel novo
    document.addEventListener('catalogo:atualizado', function () { iniciarElasticos(document); });

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
    else iniciar();
})();
