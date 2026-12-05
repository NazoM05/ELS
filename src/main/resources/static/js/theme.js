(() => {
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

  /** Marca cada botão conforme o tema ativo (lua = noturno, sol = claro). */
  function syncButtons() {
    const group = document.querySelector('.theme-toggle');
    if (!group) return;
    const dark = current() === 'dark';
    group.classList.toggle('is-dark', dark);
    group.querySelectorAll('[data-theme-set]').forEach((btn) => {
      const active = btn.getAttribute('data-theme-set') === current();
      btn.classList.toggle('is-active', active);
      btn.setAttribute('aria-pressed', String(active));
    });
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

  function buildButton(theme, icon, label) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'theme-toggle-icon theme-toggle-' + (theme === 'dark' ? 'moon' : 'sun');
    btn.setAttribute('data-theme-set', theme);
    btn.setAttribute('aria-label', label);
    btn.setAttribute('title', label);
    btn.innerHTML = '<span aria-hidden="true">' + icon + '</span>';
    btn.addEventListener('click', () => choose(theme));
    return btn;
  }

  apply(initial);

  function mount() {
    if (!noturnoLigado) return;
    let group = document.querySelector('.theme-toggle');
    if (!group) {
      group = document.createElement('div');
      group.className = 'theme-toggle';
      group.setAttribute('role', 'group');
      group.setAttribute('aria-label', 'Tema do site');
      const indicator = document.createElement('span');
      indicator.className = 'theme-toggle-indicator';
      indicator.setAttribute('aria-hidden', 'true');
      group.appendChild(indicator);
      group.appendChild(buildButton('dark', '☾', 'Ativar modo noturno'));
      group.appendChild(buildButton('light', '☼', 'Ativar modo claro'));
      document.body.appendChild(group);
    }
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
