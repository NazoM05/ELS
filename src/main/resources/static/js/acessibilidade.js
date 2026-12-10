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

    function el(tag, cls, texto) { var e = document.createElement(tag); if (cls) { e.className = cls; } if (texto) { e.textContent = texto; } return e; }
    function botao(texto, fn, pressionado) {
      var b = el('button', 'acess-op', texto); b.type = 'button';
      if (pressionado !== undefined) { b.setAttribute('aria-pressed', String(pressionado)); }
      b.addEventListener('click', fn); return b;
    }

    var cab = el('div', 'acess-cab');
    cab.appendChild(el('strong', '', 'Acessibilidade'));
    var fechar = botao('Fechar', function () { abrir(false); }); fechar.classList.add('acess-fechar'); fechar.setAttribute('aria-label', 'Fechar o menu de acessibilidade');
    fechar.textContent = '×';
    cab.appendChild(fechar);
    painel.appendChild(cab);

    function desenhar() {
      var corpo = painel.querySelector('.acess-corpo');
      if (corpo) { corpo.remove(); }
      corpo = el('div', 'acess-corpo');

      if (modos.length) {
        var g = el('div', 'acess-grupo'); g.appendChild(el('p', 'acess-rotulo', 'Cores para daltonismo'));
        var lista = el('div', 'acess-lista');
        lista.appendChild(botao('Normal', function () { prefs.daltonismo = ''; mudou(); }, prefs.daltonismo === ''));
        modos.forEach(function (m) {
          var b = botao(NOMES[m], function () { prefs.daltonismo = m; mudou(); }, prefs.daltonismo === m);
          b.title = DICAS[m]; lista.appendChild(b);
        });
        g.appendChild(lista); corpo.appendChild(g);
      }
      var extras = el('div', 'acess-grupo'); extras.appendChild(el('p', 'acess-rotulo', 'Leitura e movimento'));
      var le = el('div', 'acess-lista');
      if (cfg.contraste) { le.appendChild(botao('Alto contraste', function () { prefs.contraste = !prefs.contraste; mudou(); }, prefs.contraste)); }
      if (cfg.animacoes) { le.appendChild(botao('Reduzir animações', function () { prefs.animacoes = !prefs.animacoes; mudou(); }, prefs.animacoes)); }
      if (le.children.length) { extras.appendChild(le); corpo.appendChild(extras); }

      if (cfg.fonte) {
        var tf = el('div', 'acess-grupo'); tf.appendChild(el('p', 'acess-rotulo', 'Tamanho do texto: ' + prefs.fonte + '%'));
        var par = el('div', 'acess-lista');
        var menos = botao('A−', function () { prefs.fonte = Math.max(100, prefs.fonte - 10); mudou(); }); menos.setAttribute('aria-label', 'Diminuir o texto');
        var mais = botao('A+', function () { prefs.fonte = Math.min(150, prefs.fonte + 10); mudou(); }); mais.setAttribute('aria-label', 'Aumentar o texto');
        menos.disabled = prefs.fonte <= 100; mais.disabled = prefs.fonte >= 150;
        par.appendChild(menos); par.appendChild(mais); tf.appendChild(par); corpo.appendChild(tf);
      }
      if (cfg.audio) {
        var ga = el('div', 'acess-grupo'); ga.appendChild(el('p', 'acess-rotulo', 'Audiodescrição'));
        var falando = !!(window.speechSynthesis && window.speechSynthesis.speaking);
        var lb = botao(falando ? 'Parar a leitura' : 'Ler esta página em voz alta', function () { falando ? parar() : ler(); });
        if (!('speechSynthesis' in window)) { lb.disabled = true; ga.appendChild(lb); ga.appendChild(el('p', 'acess-nota', 'Este navegador não tem leitura em voz alta.')); }
        else { ga.appendChild(lb); ga.appendChild(el('p', 'acess-nota', 'Lê os textos e a descrição das imagens com a voz do seu aparelho.')); }
        corpo.appendChild(ga);
      }
      var rest = botao('Limpar escolhas', function () { prefs = { daltonismo: '', contraste: false, fonte: 100, animacoes: false }; parar(); mudou(); });
      rest.classList.add('acess-limpar'); corpo.appendChild(rest);
      painel.appendChild(corpo);
    }

    function mudou() { guardar(); aplicar(); desenhar(); }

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
