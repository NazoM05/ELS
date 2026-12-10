(() => {
  // Gaveta "Preferências" na borda direita (modo escuro + acessibilidade). Criada só quando alguém adiciona uma opção.
  const logo = new URL('../brand/logo-el.png', document.currentScript ? document.currentScript.src : location.href).href;
  let painelPref = null;
  window.nazoPreferencias = function () {
    if (painelPref) return painelPref;
    const g = document.createElement('div');
    g.className = 'pref-gaveta';
    g.innerHTML = '<button type="button" class="pref-aba" aria-expanded="false" aria-controls="prefPainel" aria-label="Preferências">'
      + '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M15 6l-6 6 6 6"/></svg><span>Preferências</span>'
      + '<img class="pref-logo" src="' + logo + '" alt=""></button>'
      + '<div class="pref-painel" id="prefPainel" role="group" aria-label="Preferências"><p class="pref-tit">PREFERÊNCIAS</p></div>';
    const aba = g.querySelector('.pref-aba');
    const abrir = (sim) => { g.classList.toggle('aberta', sim); aba.setAttribute('aria-expanded', String(sim)); };
    aba.addEventListener('click', () => abrir(!g.classList.contains('aberta')));
    // composedPath: o painel de acessibilidade se redesenha no clique, e o alvo já pode ter saído da página
    document.addEventListener('click', (e) => {
      if (!e.composedPath().some((n) => n === g || (n.classList && n.classList.contains('acess-painel')))) abrir(false);
    });
    // captura: roda antes do Esc do painel de acessibilidade, que fecha primeiro se estiver aberto
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && g.classList.contains('aberta') && !document.querySelector('.acess-painel:not([hidden])')) { abrir(false); aba.focus(); }
    }, true);
    document.body.appendChild(g);
    painelPref = g.querySelector('.pref-painel');
    return painelPref;
  };

  const KEY = 'nazo-theme';
  const root = document.documentElement;
  let saved = null;
  try { saved = localStorage.getItem(KEY); } catch (_) {}
  const mq = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
  // Admin pode desligar o modo noturno (Configurações > Recursos): a loja fica sempre no tema claro.
  let cfg = {};
  try { const meta = document.querySelector('meta[name="nazo-recursos"]'); if (meta) cfg = JSON.parse(meta.content); } catch (_) {}
  const noturnoLigado = cfg.noturno !== false;
  const initial = !noturnoLigado ? 'light' : saved === 'dark' || saved === 'light' ? saved : (mq && mq.matches ? 'dark' : 'light');

  /** Tema realmente ativo: sempre lido do <html>, que é a fonte da verdade. */
  function current() {
    return root.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
  }

  /** Chave "Modo escuro" acompanha o tema ativo. */
  function syncButtons() {
    const sw = document.querySelector('.pref-tema');
    if (sw) sw.setAttribute('aria-checked', String(current() === 'dark'));
  }

  function apply(theme) {
    if (!noturnoLigado) theme = 'light';
    root.setAttribute('data-theme', theme);
    syncButtons();
  }

  function choose(theme) {
    apply(theme);
    try { localStorage.setItem(KEY, theme); } catch (_) {}
  }

  apply(initial);

  function mount() {
    if (!noturnoLigado || document.querySelector('.pref-tema')) return;
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'pref-op pref-tema';
    btn.setAttribute('role', 'switch');
    btn.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>Modo escuro<span class="pref-sw" aria-hidden="true"></span>';
    btn.addEventListener('click', () => choose(current() === 'dark' ? 'light' : 'dark'));
    window.nazoPreferencias().querySelector('.pref-tit').after(btn); // sempre a primeira opção
    syncButtons();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', mount);
  else mount();

  // Impressão (etiquetas, pedidos) sai sempre no tema claro; o tema escolhido volta depois.
  let paraRestaurar = null;
  function antesDeImprimir() {
    if (paraRestaurar === null && current() === 'dark') { paraRestaurar = 'dark'; apply('light'); }
  }
  function depoisDeImprimir() {
    if (paraRestaurar !== null) { apply(paraRestaurar); paraRestaurar = null; }
  }
  window.addEventListener('beforeprint', antesDeImprimir);
  window.addEventListener('afterprint', depoisDeImprimir);
  if (window.matchMedia) {
    const pm = window.matchMedia('print');
    const onPrint = (e) => (e.matches ? antesDeImprimir() : depoisDeImprimir());
    if (pm.addEventListener) pm.addEventListener('change', onPrint);
    else if (pm.addListener) pm.addListener(onPrint);
  }

  // Se o data-theme mudar por qualquer outro caminho, os botões acompanham.
  new MutationObserver(syncButtons).observe(root, { attributes: true, attributeFilter: ['data-theme'] });

  // Outra aba trocou o tema.
  window.addEventListener('storage', (e) => {
    if (e.key === KEY && (e.newValue === 'dark' || e.newValue === 'light')) apply(e.newValue);
  });

  // Sem escolha manual salva, segue a preferência do sistema.
  if (mq && mq.addEventListener) {
    mq.addEventListener('change', (e) => {
      let stored = null;
      try { stored = localStorage.getItem(KEY); } catch (_) {}
      if (stored !== 'dark' && stored !== 'light') apply(e.matches ? 'dark' : 'light');
    });
  }
})();
