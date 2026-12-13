// Navegação, animações progressivas e pequenos recursos de leitura das páginas institucionais.
(function () {
    const page = document.querySelector('.institucional-pagina');
    const menu = document.querySelector('.institucional-menu');
    const texto = document.querySelector('.institucional-texto');
    if (!page || !texto) return;

    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    // A opção do menu de acessibilidade é própria do site e não altera a media query do sistema.
    function motionIsReduced() {
        return reduceMotion.matches || document.documentElement.hasAttribute('data-acess-animacoes');
    }
    // Celular: as abas rolam para o lado; a página atual já aparece na tela
    const abaAtual = menu && menu.querySelector('a.atual');
    if (abaAtual && window.matchMedia('(max-width: 620px)').matches) {
        const a = abaAtual.getBoundingClientRect(), m = menu.getBoundingClientRect();
        menu.scrollLeft += a.left - m.left - (m.width - a.width) / 2;
    }
    const progress = document.createElement('div');
    progress.className = 'inst-progress';
    progress.setAttribute('aria-hidden', 'true');
    progress.innerHTML = '<span></span>';
    page.appendChild(progress);
    const progressFill = progress.firstElementChild;

    const topButton = document.createElement('button');
    topButton.className = 'inst-top-button';
    topButton.type = 'button';
    topButton.setAttribute('aria-label', 'Voltar ao topo');
    topButton.innerHTML = '↑';
    page.appendChild(topButton);
    topButton.addEventListener('click', function () {
        window.scrollTo({ top: 0, behavior: motionIsReduced() ? 'auto' : 'smooth' });
    });

    function updateScrollUI() {
        const max = document.documentElement.scrollHeight - window.innerHeight;
        const ratio = max > 0 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0;
        progressFill.style.width = (ratio * 100) + '%';
        topButton.classList.toggle('visivel', window.scrollY > 420);
    }
    window.addEventListener('scroll', updateScrollUI, { passive: true });
    window.addEventListener('resize', updateScrollUI);
    updateScrollUI();

    // As páginas legais precisam permanecer legíveis mesmo quando o navegador móvel
    // não dispara o IntersectionObserver (caso em que o efeito de reveal poderia ocultar tudo).
    const paginasLegais = page.classList.contains('pg-privacidade') || page.classList.contains('pg-termos');
    const revealItems = texto.querySelectorAll('.inst-hero, .inst-page-head, .inst-section, .inst-contact-panel, .inst-shipping-summary, .inst-privacy-intro, .inst-toc, .inst-privacy-section, .inst-bottom-note');
    let revealObserver = null;
    function revealAll() {
        revealItems.forEach(function (el) { el.classList.add('inst-visible'); });
        if (revealObserver) {
            revealObserver.disconnect();
            revealObserver = null;
        }
    }
    if (paginasLegais || motionIsReduced() || !('IntersectionObserver' in window)) {
        revealAll();
    } else {
        revealObserver = new IntersectionObserver(function (entries, obs) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add('inst-visible');
                    obs.unobserve(entry.target);
                }
            });
        }, { threshold: 0.12, rootMargin: '0px 0px -36px 0px' });
        revealItems.forEach(function (el, index) {
            el.classList.add('inst-reveal');
            el.dataset.instDelay = String(index % 4);
            revealObserver.observe(el);
        });
    }

    // O controle customizado dispara "nazo-acess" após atualizar data-acess-animacoes.
    // Se a redução for ativada depois do carregamento, revela o conteúdo imediatamente.
    document.addEventListener('nazo-acess', function () {
        if (motionIsReduced()) revealAll();
    });
    if (typeof reduceMotion.addEventListener === 'function') {
        reduceMotion.addEventListener('change', function (event) {
            if (event.matches) revealAll();
        });
    }

    // Marca o tópico de privacidade que está mais próximo do topo da leitura.
    const tocLinks = Array.from(texto.querySelectorAll('.inst-toc a[href^="#"]'));
    const tocSections = tocLinks.map(function (link) {
        return document.querySelector(link.getAttribute('href'));
    }).filter(Boolean);
    if (tocSections.length && 'IntersectionObserver' in window) {
        const tocObserver = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (!entry.isIntersecting) return;
                tocLinks.forEach(function (link) {
                    if (link.getAttribute('href') === '#' + entry.target.id) {
                        link.setAttribute('aria-current', 'location');
                    } else {
                        link.removeAttribute('aria-current');
                    }
                });
            });
        }, { rootMargin: '-18% 0px -68% 0px', threshold: 0 });
        tocSections.forEach(function (section) { tocObserver.observe(section); });
    }

    // Transição curta entre as páginas institucionais; mantém Ctrl/Cmd+clique e nova aba nativos.
    if (!menu) return;
    const EXIT_MS = 160;
    menu.addEventListener('click', function (e) {
        const link = e.target.closest('a[href]');
        if (!link || e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
        if ((link.target && link.target !== '_self') || link.origin !== window.location.origin) return;
        if (link.classList.contains('atual')) {
            e.preventDefault();
            window.scrollTo({ top: 0, behavior: reduceMotion.matches ? 'auto' : 'smooth' });
            return;
        }
        if (motionIsReduced()) return;
        e.preventDefault();
        texto.classList.add('saindo');
        window.setTimeout(function () { window.location.href = link.href; }, EXIT_MS);
    });
    window.addEventListener('pageshow', function (e) {
        if (e.persisted) texto.classList.remove('saindo');
    });
})();
