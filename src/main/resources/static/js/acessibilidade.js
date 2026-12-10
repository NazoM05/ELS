/* Acessibilidade da loja: opção na gaveta Preferências (theme.js) com modos para daltonismo, alto contraste, tamanho do texto,
   reduzir animações e leitura da página em voz alta (audiodescrição). O admin define o que existe
   (Configurações > Recursos e acessibilidade, lido da meta nazo-recursos); a escolha de cada cliente fica no aparelho dele. */
(function () {
  'use strict';
  var CHAVE = 'nazo-acess';
  var root = document.documentElement;
  var cfg = {};
  try { var meta = document.querySelector('meta[name="nazo-recursos"]'); if (meta) cfg = JSON.parse(meta.content); } catch (_) {}

  if (cfg.favoritos === false) { root.setAttribute('data-sem-favoritos', ''); }
  if (!cfg.botao) { return; }

  var NOMES = { protanopia: 'Protanopia', deuteranopia: 'Deuteranopia', tritanopia: 'Tritanopia', acromatopsia: 'Escala de cinza' };
  var DICAS = { protanopia: 'dificuldade com vermelho', deuteranopia: 'dificuldade com verde', tritanopia: 'dificuldade com azul', acromatopsia: 'sem cores' };
  var MATRIZES = {
    protanopia: '0.567 0.433 0 0 0  0.558 0.442 0 0 0  0 0.242 0.758 0 0  0 0 0 1 0',
    deuteranopia: '0.625 0.375 0 0 0  0.7 0.3 0 0 0  0 0.3 0.7 0 0  0 0 0 1 0',
    tritanopia: '0.95 0.05 0 0 0  0 0.433 0.567 0 0  0 0.475 0.525 0 0  0 0 0 1 0',
    acromatopsia: '0.299 0.587 0.114 0 0  0.299 0.587 0.114 0 0  0.299 0.587 0.114 0 0  0 0 0 1 0'
  };
  var modos = (cfg.daltonismo || []).filter(function (m) { return NOMES[m]; });

  var prefs = { daltonismo: '', contraste: false, fonte: 100, animacoes: false };
  try {
    var salvo = JSON.parse(localStorage.getItem(CHAVE) || '{}');
    if (salvo && typeof salvo === 'object') {
      if (modos.indexOf(salvo.daltonismo) >= 0) { prefs.daltonismo = salvo.daltonismo; }
      prefs.contraste = !!cfg.contraste && salvo.contraste === true;
      var f = Number(salvo.fonte);
      prefs.fonte = cfg.fonte && f >= 100 && f <= 150 && f % 10 === 0 ? f : 100;
      prefs.animacoes = !!cfg.animacoes && salvo.animacoes === true;
    }
  } catch (_) {}

  function guardar() { try { localStorage.setItem(CHAVE, JSON.stringify(prefs)); } catch (_) {} }

  function aplicar() {
    if (prefs.daltonismo) { root.setAttribute('data-acess-daltonismo', prefs.daltonismo); } else { root.removeAttribute('data-acess-daltonismo'); }
    root.toggleAttribute('data-acess-contraste', prefs.contraste);
    if (prefs.fonte > 100) { root.setAttribute('data-acess-fonte', String(prefs.fonte)); } else { root.removeAttribute('data-acess-fonte'); }
    root.toggleAttribute('data-acess-animacoes', prefs.animacoes);
    try { document.dispatchEvent(new CustomEvent('nazo-acess')); } catch (_) {}
  }
  aplicar();

  function montar() {
    if (document.body.classList.contains('admin-ui')) { return; } // só a loja

    // Filtros de cor usados pelo CSS (html[data-acess-daltonismo])
    if (modos.length) {
      var ns = 'http://www.w3.org/2000/svg';
      var svg = document.createElementNS(ns, 'svg');
      svg.setAttribute('width', '0'); svg.setAttribute('height', '0');
      svg.setAttribute('class', 'acess-filtros'); svg.setAttribute('aria-hidden', 'true'); svg.setAttribute('focusable', 'false');
      modos.forEach(function (m) {
        var filtro = document.createElementNS(ns, 'filter');
        filtro.setAttribute('id', 'nazo-f-' + m);
        var cm = document.createElementNS(ns, 'feColorMatrix');
        cm.setAttribute('type', 'matrix'); cm.setAttribute('values', MATRIZES[m]);
        filtro.appendChild(cm); svg.appendChild(filtro);
      });
      document.body.appendChild(svg);
    }

    if (!window.nazoPreferencias) { return; }
    var fab = document.createElement('button');
    fab.type = 'button'; fab.className = 'pref-op acess-abrir';
    fab.setAttribute('aria-label', 'Abrir o menu de acessibilidade'); fab.setAttribute('aria-expanded', 'false');
    fab.setAttribute('aria-controls', 'acessPainel');
    fab.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="12" cy="4.5" r="2"/><path d="M5 8.5h14v2h-5.2v3.2l2.1 6.3-1.9.6L12 15.5l-2 5.1-1.9-.6 2.1-6.3v-3.2H5z"/></svg>Acessibilidade<em aria-hidden="true">›</em>';

    var painel = document.createElement('div');
    painel.id = 'acessPainel'; painel.className = 'acess-painel'; painel.hidden = true;
    painel.setAttribute('role', 'dialog'); painel.setAttribute('aria-label', 'Acessibilidade');

    var ICONES = {
      pessoa: '<circle cx="12" cy="4.5" r="2" fill="currentColor" stroke="none"/><path d="M5 8.5h14v2h-5.2v3.2l2.1 6.3-1.9.6L12 15.5l-2 5.1-1.9-.6 2.1-6.3v-3.2H5z" fill="currentColor" stroke="none"/>',
      olho: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/>',
      livro: '<path d="M12 7v14"/><path d="M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3Z"/>',
      contraste: '<circle cx="12" cy="12" r="9"/><path d="M12 3a9 9 0 0 1 0 18Z" fill="currentColor"/>',
      pausa: '<rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/>',
      texto: '<path d="M4 7V4h16v3"/><path d="M9 20h6"/><path d="M12 4v16"/>',
      som: '<path d="M11 5 6 9H2v6h4l5 4Z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/><path d="M19 5a10 10 0 0 1 0 14"/>',
      parar: '<rect x="6" y="6" width="12" height="12" rx="2"/>',
      limpar: '<path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/>',
      fechar: '<path d="M18 6 6 18M6 6l12 12"/>'
    };
    function ico(nome) { return '<svg class="acess-ico" viewBox="0 0 24 24" aria-hidden="true" focusable="false">' + ICONES[nome] + '</svg>'; }
    function el(tag, cls, texto) { var e = document.createElement(tag); if (cls) { e.className = cls; } if (texto) { e.textContent = texto; } return e; }
    // icone: nome em ICONES; o texto continua sendo o nome acessível do botão
    function botao(texto, fn, pressionado, icone) {
      var b = el('button', 'acess-op', texto); b.type = 'button';
      if (icone) { b.insertAdjacentHTML('afterbegin', ico(icone)); }
      if (pressionado !== undefined) { b.setAttribute('aria-pressed', String(pressionado)); }
      b.addEventListener('click', fn); return b;
    }

    var cab = el('div', 'acess-cab');
    var tit = el('div', 'acess-tit');
    tit.innerHTML = '<span class="acess-selo">' + ico('pessoa') + '</span><span><strong>Acessibilidade</strong><small>Ajuste a loja do seu jeito</small></span>';
    cab.appendChild(tit);
    var fechar = botao('Fechar', function () { abrir(false); }); fechar.classList.add('acess-fechar'); fechar.setAttribute('aria-label', 'Fechar o menu de acessibilidade');
    fechar.textContent = ''; fechar.insertAdjacentHTML('afterbegin', ico('fechar'));
    cab.appendChild(fechar);
    painel.appendChild(cab);

    function desenhar() {
      var corpo = painel.querySelector('.acess-corpo');
      if (corpo) { corpo.remove(); }
      function rotulo(g, texto, icone) { var r = el('p', 'acess-rotulo', texto); r.insertAdjacentHTML('afterbegin', ico(icone)); g.appendChild(r); }
      // Liga/desliga em linha inteira: ícone, nome e chave
      function chave(texto, icone, ligado, fn) {
        var b = botao(texto, fn, ligado, icone); b.classList.add('acess-chave');
        b.insertAdjacentHTML('beforeend', '<span class="pref-sw" aria-hidden="true"></span>'); return b;
      }
      corpo = el('div', 'acess-corpo');

      if (modos.length) {
        var g = el('div', 'acess-grupo'); rotulo(g, 'Cores para daltonismo', 'olho');
        var lista = el('div', 'acess-lista acess-cores');
        // amostra de cores passando pelo próprio filtro: mostra como a loja fica no modo
        function cor(m, nome, dica) {
          var b = botao(nome, function () { prefs.daltonismo = m; mudou(); }, prefs.daltonismo === m);
          b.insertAdjacentHTML('afterbegin', '<span class="acess-amostra"' + (m ? ' data-modo="' + m + '"' : '') + ' aria-hidden="true"></span>');
          b.insertAdjacentHTML('beforeend', '<small>' + dica + '</small>');
          lista.appendChild(b);
        }
        cor('', 'Normal', 'cores originais');
        modos.forEach(function (m) { cor(m, NOMES[m], DICAS[m]); });
        g.appendChild(lista); corpo.appendChild(g);
      }
      var extras = el('div', 'acess-grupo'); rotulo(extras, 'Leitura e movimento', 'livro');
      var le = el('div', 'acess-linhas');
      if (cfg.contraste) { le.appendChild(chave('Alto contraste', 'contraste', prefs.contraste, function () { prefs.contraste = !prefs.contraste; mudou(); })); }
      if (cfg.animacoes) { le.appendChild(chave('Reduzir animações', 'pausa', prefs.animacoes, function () { prefs.animacoes = !prefs.animacoes; mudou(); })); }
      if (le.children.length) { extras.appendChild(le); corpo.appendChild(extras); }

      if (cfg.fonte) {
        var tf = el('div', 'acess-grupo'); rotulo(tf, 'Tamanho do texto', 'texto');
        var par = el('div', 'acess-passo');
        var menos = botao('A−', function () { prefs.fonte = Math.max(100, prefs.fonte - 10); mudou(); }); menos.setAttribute('aria-label', 'Diminuir o texto');
        var mais = botao('A+', function () { prefs.fonte = Math.min(150, prefs.fonte + 10); mudou(); }); mais.setAttribute('aria-label', 'Aumentar o texto');
        menos.disabled = prefs.fonte <= 100; mais.disabled = prefs.fonte >= 150;
        var valor = el('output', 'acess-valor', prefs.fonte + '%'); valor.setAttribute('aria-live', 'polite');
        par.appendChild(menos); par.appendChild(valor); par.appendChild(mais); tf.appendChild(par); corpo.appendChild(tf);
      }
      if (cfg.audio) {
        var ga = el('div', 'acess-grupo'); rotulo(ga, 'Audiodescrição', 'som');
        var falando = !!(window.speechSynthesis && window.speechSynthesis.speaking);
        var lb = botao(falando ? 'Parar a leitura' : 'Ler esta página em voz alta', function () { falando ? parar() : ler(); }, undefined, falando ? 'parar' : 'som');
        lb.classList.add('acess-ler');
        if (!('speechSynthesis' in window)) { lb.disabled = true; ga.appendChild(lb); ga.appendChild(el('p', 'acess-nota', 'Este navegador não tem leitura em voz alta.')); }
        else { ga.appendChild(lb); ga.appendChild(el('p', 'acess-nota', 'Lê os textos e a descrição das imagens com a voz do seu aparelho.')); }
        corpo.appendChild(ga);
      }
      var rest = botao('Limpar escolhas', function () { prefs = { daltonismo: '', contraste: false, fonte: 100, animacoes: false }; parar(); mudou(); });
      rest.classList.add('acess-limpar'); rest.insertAdjacentHTML('afterbegin', ico('limpar')); corpo.appendChild(rest);
      painel.appendChild(corpo);
    }

    // o painel se redesenha a cada escolha: devolve o foco ao mesmo botão para quem usa teclado ou leitor de tela
    function mudou() {
      var ops = Array.prototype.slice.call(painel.querySelectorAll('.acess-op')), i = ops.indexOf(document.activeElement);
      guardar(); aplicar(); desenhar();
      var novo = painel.querySelectorAll('.acess-op')[i];
      if (i >= 0 && novo) { (novo.disabled ? novo.parentNode.querySelector('.acess-op:not([disabled])') || painel.querySelector('.acess-fechar') : novo).focus(); }
    }

    // Leitura em voz alta: texto da área principal + descrição (alt) das imagens, em pedaços curtos
    function textoDaPagina() {
      var area = document.querySelector('main') || document.body;
      var partes = [document.title];
      var andador = document.createTreeWalker(area, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT, {
        acceptNode: function (n) {
          if (n.nodeType === 1) {
            var t = n.tagName;
            t = t.toUpperCase();
            if (t === 'SCRIPT' || t === 'STYLE' || t === 'NOSCRIPT' || t === 'SVG' || n.hidden || n.getAttribute('aria-hidden') === 'true') { return NodeFilter.FILTER_REJECT; }
            return t === 'IMG' ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP;
          }
          return n.nodeValue.trim() ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
        }
      });
      var no;
      while ((no = andador.nextNode())) {
        if (no.nodeType === 3) { partes.push(no.nodeValue.replace(/\s+/g, ' ').trim()); }
        else if (no.getAttribute('alt')) { partes.push('Imagem: ' + no.getAttribute('alt').trim() + '.'); }
      }
      return partes.join('. ').replace(/\.\s*\./g, '.').slice(0, 4000);
    }
    function pedacos(texto) {
      var frases = texto.match(/[^.!?]+[.!?]?/g) || [texto], saida = [], atual = '';
      frases.forEach(function (f) {
        if ((atual + f).length > 180 && atual) { saida.push(atual); atual = ''; }
        atual += f;
      });
      if (atual.trim()) { saida.push(atual); }
      return saida;
    }
    function ler() {
      if (!('speechSynthesis' in window)) { return; }
      window.speechSynthesis.cancel();
      var fila = pedacos(textoDaPagina()), i = 0;
      function proximo() {
        if (i >= fila.length) { desenhar(); return; }
        var u = new SpeechSynthesisUtterance(fila[i++]);
        u.lang = 'pt-BR'; u.onend = proximo; u.onerror = function () { desenhar(); };
        window.speechSynthesis.speak(u);
      }
      proximo(); setTimeout(desenhar, 50);
    }
    function parar() { if ('speechSynthesis' in window) { window.speechSynthesis.cancel(); } setTimeout(desenhar, 50); }

    function abrir(sim) {
      painel.hidden = !sim; fab.setAttribute('aria-expanded', String(sim));
      if (sim) { desenhar(); var primeiro = painel.querySelector('.acess-op:not([disabled])'); if (primeiro) { primeiro.focus(); } }
      else { fab.focus(); }
    }
    fab.addEventListener('click', function () { abrir(painel.hidden); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && !painel.hidden) { abrir(false); } });
    window.addEventListener('pagehide', function () { if ('speechSynthesis' in window) { window.speechSynthesis.cancel(); } });

    document.body.appendChild(painel);
    window.nazoPreferencias().appendChild(fab);
  }

  if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', montar); } else { montar(); }
})();

/* Celular: os botões flutuantes (acessibilidade, tema, painel) cobrem o conteúdo. Ao rolar para baixo eles se recolhem;
   voltam ao rolar para cima, ao parar no fim da página ou depois de 1,5 s parado. */
(function () {
  var raiz = document.documentElement, ultimo = window.scrollY, espera = null;
  var estreito = window.matchMedia('(max-width: 760px)');
  function mostrar() { raiz.classList.remove('fab-recolhido'); }
  window.addEventListener('scroll', function () {
    var y = window.scrollY;
    if (!estreito.matches) { mostrar(); ultimo = y; return; }
    var noFim = y + window.innerHeight >= document.documentElement.scrollHeight - 4;
    if (y > ultimo + 6 && y > 80 && !noFim) { raiz.classList.add('fab-recolhido'); }
    else if (y < ultimo - 6 || noFim) { mostrar(); }
    ultimo = y;
    clearTimeout(espera); espera = setTimeout(mostrar, 1500);
  }, { passive: true });
})();
