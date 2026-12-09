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

    var dots = slides.map(function (_, i) {
      var b = document.createElement('button');
      b.type = 'button';
      b.className = 'hero__dot';
      b.setAttribute('aria-label', 'Ver anúncio ' + (i + 1) + ' de ' + slides.length);
      b.addEventListener('click', function () { go(i); });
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

    function go(i) {
      current = (i + slides.length) % slides.length;
      marcar();
      restart();
    }

    function restart() {
      clearTimeout(timer);
      if (semMovimento() || hero.classList.contains('is-paused') || document.hidden) return;
      timer = setTimeout(function () { go(current + 1); }, DELAY);
    }
    function pausar() { hero.classList.add('is-paused'); clearTimeout(timer); }
    function retomar() { hero.classList.remove('is-paused'); restart(); }

    hero.querySelector('.hero__nav--prev').addEventListener('click', function () { go(current - 1); });
    hero.querySelector('.hero__nav--next').addEventListener('click', function () { go(current + 1); });

    hero.addEventListener('mouseenter', pausar);
    hero.addEventListener('mouseleave', function () { if (!hero.contains(document.activeElement)) retomar(); });
    hero.addEventListener('focusin', pausar);
    hero.addEventListener('focusout', function (e) { if (!hero.contains(e.relatedTarget)) retomar(); });

    hero.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowLeft') { e.preventDefault(); go(current - 1); }
      if (e.key === 'ArrowRight') { e.preventDefault(); go(current + 1); }
    });

    var startX = null;
    hero.addEventListener('touchstart', function (e) { startX = e.touches[0].clientX; }, { passive: true });
    hero.addEventListener('touchend', function (e) {
      if (startX === null) return;
      var dx = e.changedTouches[0].clientX - startX;
      if (Math.abs(dx) > 40) go(current + (dx < 0 ? 1 : -1));
      startX = null;
    });

    document.addEventListener('visibilitychange', function () { if (document.hidden) clearTimeout(timer); else restart(); });
    document.addEventListener('nazo-acess', restart);

    marcar();
    restart();
  });
})();
