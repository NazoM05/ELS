// Banner de campanhas da home (fragmentos :: banner-novidades).
// Troca sozinho a cada DELAY ms; pausa com o mouse, com o foco no teclado, com a aba escondida
// e quando o sistema ou o menu de acessibilidade pede menos animação.
(function () {
  var DELAY = 6500; // mesmo valor de --hero-delay no site.css

  document.querySelectorAll('[data-hero]').forEach(function (hero) {
    var slides = Array.prototype.slice.call(hero.querySelectorAll('.hero__slide'));
    var dotsBox = hero.querySelector('.hero__dots');
    if (slides.length < 2 || !dotsBox) return;

    var sistemaReduz = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    function semMovimento() {
      return sistemaReduz || document.documentElement.hasAttribute('data-acess-animacoes');
    }
    var current = Math.max(0, slides.findIndex(function (s) { return s.classList.contains('is-active'); }));
    var timer = null;
    // Clique/toque pode dar foco ao botão de navegação. Esse foco não deve manter
    // o autoplay pausado depois que o ponteiro sair do banner.
    var focoPorPonteiro = false;

    var dots = slides.map(function (_, i) {
      var b = document.createElement('button');
      b.type = 'button';
      b.className = 'hero__dot';
      b.setAttribute('aria-label', 'Ver anúncio ' + (i + 1) + ' de ' + slides.length);
      b.addEventListener('click', function () { go(i, true); });
      dotsBox.appendChild(b);
      return b;
    });

    function marcar() {
      slides.forEach(function (s, k) {
        var ativo = k === current;
        s.classList.toggle('is-active', ativo);
        s.setAttribute('aria-hidden', ativo ? 'false' : 'true');
        // link de slide escondido fora da ordem do Tab
        s.querySelectorAll('a, button').forEach(function (el) {
          if (ativo) el.removeAttribute('tabindex'); else el.setAttribute('tabindex', '-1');
        });
      });
      dots.forEach(function (d, k) {
        d.classList.remove('is-active');
        d.setAttribute('aria-current', k === current ? 'true' : 'false');
      });
      void dots[current].offsetWidth; // reinicia a barra de progresso
      dots[current].classList.add('is-active');
    }

    // Uma navegação manual inicia um novo ciclo completo, mesmo se o ponteiro
    // estiver sobre o banner. O hover continua pausando normalmente até a
    // próxima interação; assim, clicar nas setas não deixa o carrossel travado.
    function go(i, retomarAposInteracao) {
      if (retomarAposInteracao) hero.classList.remove('is-paused');
      current = (i + slides.length) % slides.length;
      marcar();
      restart(retomarAposInteracao);
    }

    function restart(forcar) {
      clearTimeout(timer);
      if (forcar) hero.classList.remove('is-paused');
      if (semMovimento() || hero.classList.contains('is-paused') || document.hidden) return;
      timer = setTimeout(function () { go(current + 1, false); }, DELAY);
    }
    function pausar() { hero.classList.add('is-paused'); clearTimeout(timer); }
    function retomar() {
      // Só reinicia ao sair de uma pausa real. Se uma seta já retomou o ciclo
      // enquanto o ponteiro ainda estava sobre o banner, não mexe no timer.
      if (!hero.classList.contains('is-paused')) return;
      hero.classList.remove('is-paused');
      marcar(); // reinicia a barra junto com o novo intervalo completo
      restart();
    }

    var anterior = hero.querySelector('.hero__nav--prev');
    var proximo = hero.querySelector('.hero__nav--next');
    if (anterior) anterior.addEventListener('click', function () { go(current - 1, true); });
    if (proximo) proximo.addEventListener('click', function () { go(current + 1, true); });

    // Registra foco provocado por mouse/toque para diferenciá-lo do foco via teclado.
    hero.addEventListener('pointerdown', function () { focoPorPonteiro = true; });
    hero.addEventListener('mouseenter', pausar);
    hero.addEventListener('mouseleave', function () {
      if (focoPorPonteiro || !hero.contains(document.activeElement)) retomar();
    });
    hero.addEventListener('focusin', function () { if (!focoPorPonteiro) pausar(); });
    hero.addEventListener('focusout', function (e) {
      if (!hero.contains(e.relatedTarget)) {
        focoPorPonteiro = false;
        retomar();
      }
    });

    hero.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowLeft') { e.preventDefault(); go(current - 1, true); }
      if (e.key === 'ArrowRight') { e.preventDefault(); go(current + 1, true); }
    });

    var startX = null;
    hero.addEventListener('touchstart', function (e) { startX = e.touches[0].clientX; }, { passive: true });
    hero.addEventListener('touchend', function (e) {
      if (startX === null) return;
      var dx = e.changedTouches[0].clientX - startX;
      if (Math.abs(dx) > 40) go(current + (dx < 0 ? 1 : -1), true);
      startX = null;
    });

    document.addEventListener('visibilitychange', function () { if (document.hidden) clearTimeout(timer); else restart(); });
    document.addEventListener('nazo-acess', restart);

    marcar();
    restart();
  });
})();
