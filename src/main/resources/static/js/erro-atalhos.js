// Página 404: filtra os atalhos enquanto a pessoa digita e, no Enter, leva direto à página quando o termo
// aponta claramente para um atalho ("outlet" -> /outlet). Sem atalho claro, segue a busca de produtos.
(function () {
  var form = document.querySelector('[data-erro-atalhos]');
  if (!form) return;
  var campo = form.querySelector('input[type="search"]');
  var itens = Array.prototype.slice.call(document.querySelectorAll('.erro-atalhos [data-termos]'));
  var vazio = document.querySelector('.erro-atalhos-vazio');

  function norm(s) { return (s || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim(); }

  function distancia(a, b) { // Levenshtein com troca de letras vizinhas ("outlte"), só para palavras curtas
    var d = [], i, j;
    for (i = 0; i <= a.length; i++) d[i] = [i];
    for (j = 0; j <= b.length; j++) d[0][j] = j;
    for (i = 1; i <= a.length; i++)
    for (j = 1; j <= b.length; j++) {
      d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
    }
    return d[a.length][b.length];
  }

  // 3 = palavra igual, 2 = começa com o que foi digitado (ou o texto contém a palavra), 1 = um erro de digitação
  function pontos(el, q) {
    var palavras = norm(el.textContent + ' ' + el.getAttribute('data-termos')).split(/[\s,]+/), melhor = 0;
    palavras.forEach(function (p) {
      if (!p) return;
      if (p === q) melhor = Math.max(melhor, 3);
      else if (p.indexOf(q) === 0 || (p.length >= 4 && q.indexOf(p) >= 0)) melhor = Math.max(melhor, 2);
      else if (q.length >= 4 && Math.abs(p.length - q.length) <= 1 && distancia(p, q) <= 1) melhor = Math.max(melhor, 1);
    });
    return melhor;
  }

  function ordenados() {
    var q = norm(campo.value);
    return itens.map(function (el) { return { el: el, p: q ? pontos(el, q) : 0 }; })
      .filter(function (x) { return !q || x.p > 0; })
      .sort(function (a, b) { return b.p - a.p; });
  }

  var caixa = document.querySelector('.erro-atalhos');
  var MAXIMO = 5; // poucas sugestões: no celular a lista inteira ocupava a tela

  function filtrar() {
    var digitou = norm(campo.value) !== '';
    var visiveis = digitou ? ordenados().slice(0, MAXIMO) : [];
    itens.forEach(function (el) { el.parentNode.hidden = visiveis.every(function (x) { return x.el !== el; }); });
    if (caixa) caixa.hidden = !digitou;
    if (vazio) vazio.hidden = visiveis.length > 0;
  }

  campo.addEventListener('input', filtrar);
  filtrar();
  form.addEventListener('submit', function (e) {
    if (!norm(campo.value)) return;
    var lista = ordenados();
    var claro = lista.length && (lista.length === 1 || lista[0].p > lista[1].p) && (lista[0].p >= 2 || lista.length === 1);
    if (claro) { e.preventDefault(); window.location.href = lista[0].el.href; }
  });
})();
