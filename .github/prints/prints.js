// Tira os prints das telas para a apresentação. Roda no GitHub Actions com a loja no ar em localhost:8080.
const { chromium, devices } = require('playwright');
const fs = require('fs');
const BASE = 'http://localhost:8080';
const OUT = 'prints';
fs.mkdirSync(OUT, { recursive: true });
const log = (...a) => console.log(...a);

async function shot(page, nome, url, opts = {}) {
  try {
    if (url) await page.goto(BASE + url, { waitUntil: 'networkidle', timeout: 30000 });
    await page.waitForTimeout(opts.espera ?? 900);
    // revela tudo que aparece ao rolar (reveal-scroll.js)
    await page.evaluate(() => document.querySelectorAll('*').forEach(e => e.classList.add('revelado', 'visivel', 'is-visible')));
    await page.screenshot({ path: `${OUT}/${nome}.png`, fullPage: opts.full ?? false });
    log('ok', nome, page.url());
  } catch (e) { log('FALHOU', nome, e.message); }
}

async function login(page, user, senha) {
  await page.goto(BASE + '/login');
  await page.fill('#username', user);
  await page.fill('input[name=password]', senha);
  await Promise.all([page.waitForNavigation(), page.locator('form:has(#username)').evaluate(f => f.requestSubmit())]);
}

async function enviar(page, seletorForm) {
  await Promise.all([page.waitForNavigation({ timeout: 30000 }), page.locator(seletorForm).first().evaluate(f => f.requestSubmit())]);
}

(async () => {
  const browser = await chromium.launch();
  const desk = { viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1, locale: 'pt-BR' };

  // ---------------- Hover dos cards e botão virar
  {
    const erros = [];
    const C = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'pt-BR' });
    const p = await C.newPage(); p.on('pageerror', e => erros.push('desk ' + e.message));
    try {
      await p.goto(BASE + '/catalogo', { waitUntil: 'networkidle' }); await p.waitForTimeout(1200);
      const card = p.locator('.produto-media.tem-costas').first();
      log('HOVER cards com costas', await p.locator('.produto-media.tem-costas').count(), 'botao virar visivel desk', await p.locator('.btn-virar').first().isVisible().catch(() => 'n/a'));
      await card.scrollIntoViewIfNeeded(); await card.hover();
      const amostras = [];
      for (let t = 0; t < 6; t++) { amostras.push(await card.evaluate(m => getComputedStyle(m.querySelector('.img-frente')).opacity + '/' + getComputedStyle(m.querySelector('.img-costas')).clipPath)); await p.waitForTimeout(70); }
      log('HOVER entrando (frente opacidade/costas clip)', amostras.join(' ; '));
      await card.screenshot({ path: `${OUT}/hv-01-hover.png` });
      await p.mouse.move(5, 5);
      const saida = [];
      for (let t = 0; t < 5; t++) { saida.push(await card.evaluate(m => getComputedStyle(m.querySelector('.img-frente')).opacity)); await p.waitForTimeout(70); }
      log('HOVER saindo (frente opacidade)', saida.join(' ; '));
    } catch (e) { log('FALHOU hover desk', e.message); }
    await C.close();
    const M = await browser.newContext({ ...devices['Pixel 7'], locale: 'pt-BR' });
    const m = await M.newPage(); m.on('pageerror', e => erros.push('cel ' + e.message));
    try {
      await m.goto(BASE + '/catalogo', { waitUntil: 'networkidle' }); await m.waitForTimeout(1200);
      const b = m.locator('.btn-virar').first();
      await b.scrollIntoViewIfNeeded();
      log('HOVER cel botoes', await m.locator('.btn-virar').count(), 'visivel', await b.isVisible());
      await b.tap(); await m.waitForTimeout(450);
      log('HOVER cel depois do toque', m.url(), await b.getAttribute('aria-pressed'), await b.evaluate(x => x.parentElement.querySelector('.produto-media').className));
      await b.evaluate(x => x.closest('.produto-card').scrollIntoView({ block: 'center' }));
      await m.screenshot({ path: `${OUT}/hv-02-cel-costas.png` });
      await b.tap(); await m.waitForTimeout(450);
      log('HOVER cel segundo toque', await b.getAttribute('aria-pressed'));
    } catch (e) { log('FALHOU hover cel', e.message); }
    await M.close();
    log('HOVER erros', JSON.stringify(erros));
  }
  process.exit(0);

  // ---------------- Motion: verifica as animações e que nada quebrou
  {
    const erros = [];
    const C = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'pt-BR' });
    const p = await C.newPage();
    p.on('pageerror', e => erros.push('desk ' + e.message));
    try {
      await p.goto(BASE + '/', { waitUntil: 'networkidle' }); await p.waitForTimeout(1500);
      await p.locator('.novidades .btn-favorito').first().click(); await p.waitForTimeout(120);
      await p.screenshot({ path: `${OUT}/mo-01-favorito.png`, clip: { x: 0, y: 0, width: 1440, height: 900 } });
      log('MOTION favorito ativo', await p.locator('.novidades .btn-favorito').first().evaluate(b => b.classList.contains('ativo')), 'contador', await p.locator('#wishlistQtdTotal').textContent());
      await p.locator('#menuBtn').click(); await p.waitForTimeout(300);
      log('MOTION menu', await p.locator('#menuBtn').getAttribute('class'), await p.locator('#menuBtn').getAttribute('aria-expanded'));
      await p.screenshot({ path: `${OUT}/mo-02-menu.png` });
      await p.locator('#overlay').click({ force: true }); await p.waitForTimeout(300);
      await p.locator('.novidades .produto-card a.produto-media').first().click();
      await p.waitForLoadState('networkidle'); await p.waitForTimeout(1200);
      log('MOTION detalhe url', p.url(), 'vt', await p.evaluate(() => getComputedStyle(document.getElementById('imagemPrincipal')).viewTransitionName));
      const tam = p.locator('.detalhes-tamanhos button:not([disabled])').first();
      if (await tam.count()) await tam.click();
      const add = p.locator('.detalhes-botoes .js-add-carrinho:not([data-ir-checkout])').first();
      await add.click(); await p.waitForTimeout(200);
      log('MOTION botao', await add.getAttribute('class'), 'sacola', await p.locator('#carrinhoQtdTotal').textContent());
      await p.screenshot({ path: `${OUT}/mo-03-adicionado.png` });
      await p.waitForTimeout(1500);
      log('MOTION url depois', p.url(), await p.title());
      if (!p.url().includes('/detalhes/')) await p.goBack({ waitUntil: 'networkidle' });
      log('MOTION gaveta ja aberta?', await p.evaluate(() => document.querySelector('.el-cart-backdrop')?.className), 'no topo:', await p.evaluate(() => { const b = document.getElementById('btnAbrirCarrinho').getBoundingClientRect(); const e = document.elementFromPoint(b.x + b.width/2, b.y + b.height/2); return e ? e.tagName + '.' + e.className + '#' + e.id : 'nada'; }));
      await p.locator('#btnAbrirCarrinho').click({ timeout: 5000 }).catch(e => log('MOTION abrir falhou', e.message.split('\n').slice(0,6).join(' | ')));
      await p.waitForTimeout(500);
      log('MOTION carrinho itens', await p.locator('.el-cart-item').count());
      await p.screenshot({ path: `${OUT}/mo-04-carrinho.png` });
      await p.locator('#btnFecharCarrinho').click({ timeout: 5000 }).catch(e => log('MOTION fechar falhou', e.message.split('\n').slice(0,6).join(' | '))); await p.waitForTimeout(400);
      await p.locator('#btnAmpliar').click({ timeout: 5000 }).catch(e => log('MOTION ampliar falhou', e.message.split('\n').slice(0,6).join(' | '))); await p.waitForTimeout(150);
      await p.screenshot({ path: `${OUT}/mo-05-zoom-abrindo.png` });
      await p.waitForTimeout(400);
      log('MOTION zoom aberto', await p.locator('#zoomModal').evaluate(m => !m.hidden));
      await p.keyboard.press('Escape');
      await p.locator('.detalhes-mais > summary').click({ timeout: 5000 }).catch(e => log('MOTION acordeao falhou', e.message.split('\n').slice(0,6).join(' | '))); await p.waitForTimeout(300);
      log('MOTION acordeao', await p.locator('.detalhes-mais').evaluate(d => d.open));
    } catch (e) { log('FALHOU motion desk', e.message); }
    await C.close();
    const M = await browser.newContext({ ...devices['Pixel 7'], locale: 'pt-BR' });
    const m = await M.newPage();
    m.on('pageerror', e => erros.push('cel ' + e.message));
    try {
      await m.goto(BASE + '/', { waitUntil: 'networkidle' }); await m.waitForTimeout(1500);
      const det = await m.locator('a[href*="/detalhes/"]').first().getAttribute('href');
      await m.goto(BASE + det, { waitUntil: 'networkidle' }); await m.waitForTimeout(1200);
      await m.evaluate(() => window.scrollTo(0, 500)); await m.waitForTimeout(500);
      await m.screenshot({ path: `${OUT}/mo-06-celular-barra.png` });
      const r = await m.locator('.detalhes-botoes').boundingBox();
      log('MOTION barra diag', await m.evaluate(() => { const b = document.querySelector('.detalhes-botoes'); const cs = getComputedStyle(b); const out = ['pos=' + cs.position + ' bottom=' + cs.bottom + ' w=' + innerWidth]; for (let e = b.parentElement; e; e = e.parentElement) { const c = getComputedStyle(e); const f = [c.transform !== 'none' && 'transform:' + c.transform, c.filter !== 'none' && 'filter', c.backdropFilter && c.backdropFilter !== 'none' && 'backdrop', c.contain !== 'none' && 'contain:' + c.contain, c.willChange !== 'auto' && 'will-change:' + c.willChange, c.perspective !== 'none' && 'perspective', c.containerType && c.containerType !== 'normal' && 'container:' + c.containerType].filter(Boolean); if (f.length) out.push(e.tagName + '.' + e.className + ' ' + f.join(',')); } return out.join(' || '); }));
      log('MOTION barra celular', JSON.stringify(r), 'janela', m.viewportSize().height);
      await m.locator('.detalhes-tamanhos button:not([disabled])').first().tap();
      await m.locator('.detalhes-botoes .js-add-carrinho:not([data-ir-checkout])').first().tap(); await m.waitForTimeout(300);
      log('MOTION celular sacola', await m.locator('#carrinhoQtdTotal').textContent());
    } catch (e) { log('FALHOU motion celular', e.message); }
    await M.close();
    log('MOTION erros', JSON.stringify(erros));
  }
  process.exit(0);

  // ---------------- LinkedIn: telas em alta resolução
  {
    const L = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: 'pt-BR' });
    const lp = await L.newPage();
    const revela = () => lp.evaluate(() => document.querySelectorAll('*').forEach(e => e.classList.add('revelado', 'visivel', 'is-visible')));
    try {
      await lp.goto(BASE + '/', { waitUntil: 'networkidle' }); await lp.waitForTimeout(2500); await revela();
      await lp.screenshot({ path: `${OUT}/li-01-home.png` });
      const nov = lp.locator('.novidades').first();
      await nov.scrollIntoViewIfNeeded(); await lp.waitForTimeout(800);
      await lp.evaluate(() => window.scrollBy(0, -110)); await lp.waitForTimeout(500);
      await lp.screenshot({ path: `${OUT}/li-02-novidades.png` });
      const fil = lp.locator('.filtros-loja').first();
      await fil.scrollIntoViewIfNeeded(); await lp.evaluate(() => window.scrollBy(0, -130));
      await lp.locator('.filtro-drop').nth(1).locator('summary').click(); await lp.waitForTimeout(700);
      await lp.screenshot({ path: `${OUT}/li-03-filtros.png` });
      await lp.locator('.filtros-loja input[name="categoria"]').first().check(); await lp.waitForTimeout(2500);
      await lp.keyboard.press('Escape'); await lp.waitForTimeout(400); await revela();
      await lp.screenshot({ path: `${OUT}/li-04-filtrado.png` });
      await lp.evaluate(() => window.scrollTo(0, document.body.scrollHeight)); await lp.waitForTimeout(900); await revela();
      await lp.screenshot({ path: `${OUT}/li-05-rodape.png` });
      const det = await lp.locator('a[href^="/detalhes/"]').first().getAttribute('href').catch(() => '/detalhes/1');
      await lp.goto(BASE + det, { waitUntil: 'networkidle' }); await lp.waitForTimeout(2000); await revela();
      await lp.screenshot({ path: `${OUT}/li-06-produto.png` });
      await lp.goto(BASE + '/colecao/tricolor', { waitUntil: 'networkidle' }); await lp.waitForTimeout(2000); await revela();
      await lp.screenshot({ path: `${OUT}/li-07-tricolor.png` });
      await lp.goto(BASE + '/colecao/urban-culture', { waitUntil: 'networkidle' }); await lp.waitForTimeout(2000); await revela();
      await lp.screenshot({ path: `${OUT}/li-08-urban.png` });
      log('ok linkedin desktop');
    } catch (e) { log('FALHOU linkedin', e.message); }
    await L.close();
    const M = await browser.newContext({ ...devices['iPhone 13'], locale: 'pt-BR' });
    const mp = await M.newPage();
    try {
      await mp.goto(BASE + '/', { waitUntil: 'networkidle' }); await mp.waitForTimeout(2500);
      await mp.evaluate(() => document.querySelectorAll('*').forEach(e => e.classList.add('revelado', 'visivel', 'is-visible')));
      await mp.screenshot({ path: `${OUT}/li-09-celular-home.png` });
      await mp.locator('.novidades').first().scrollIntoViewIfNeeded(); await mp.evaluate(() => window.scrollBy(0, -90)); await mp.waitForTimeout(800);
      await mp.screenshot({ path: `${OUT}/li-10-celular-novidades.png` });
      log('ok linkedin celular');
    } catch (e) { log('FALHOU linkedin celular', e.message); }
    await M.close();
    try {
      const A = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: 'pt-BR' });
      const ap = await A.newPage();
      await login(ap, 'admin', '1234');
      await ap.goto(BASE + '/admin/dashboard', { waitUntil: 'networkidle' }); await ap.waitForTimeout(2000);
      await ap.screenshot({ path: `${OUT}/li-11-admin-dashboard.png` });
      await ap.goto(BASE + '/admin/configuracoes?secao=aparencia', { waitUntil: 'networkidle' }); await ap.waitForTimeout(2000);
      await ap.screenshot({ path: `${OUT}/li-12-admin-config.png` });
      await A.close();
      log('ok linkedin admin');
    } catch (e) { log('FALHOU linkedin admin', e.message); }
  }

  // ---------------- visitante
  let ctx = await browser.newContext(desk);
  let page = await ctx.newPage();
  await shot(page, '01-home', '/', { espera: 2000 });
  await shot(page, '01b-home-completa', '/', { full: true, espera: 2000 });
  await shot(page, '02-colecao-vice-city', '/colecao/vice-city', { espera: 1500 });
  await shot(page, '03-colecao-tricolor', '/colecao/tricolor', { espera: 1500 });
  await shot(page, '03b-colecao-urban-culture', '/colecao/urban-culture', { espera: 1500 });
  await shot(page, '04-outlet', '/outlet', { espera: 1500 });
  await shot(page, '05-busca', '/home?busca=camiseta', { espera: 1500 });
  // primeiro produto da home
  await page.goto(BASE + '/');
  const link = await page.locator('a[href^="/detalhes/"]').first().getAttribute('href').catch(() => '/detalhes/1');
  await shot(page, '06-produto', link, { espera: 1500 });
  await shot(page, '07-frete-e-entrega-mapa', '/frete-e-entrega', { espera: 2000 });
  await shot(page, '08-trocas-e-devolucoes', '/trocas-e-devolucoes');
  await shot(page, '09-sobre', '/sobre');
  await shot(page, '10-login', '/login');
  await shot(page, '11-criar-conta', '/criar-conta');
  await shot(page, '12-esqueci-senha', '/esqueci-senha');
  await ctx.close();

  // ---------------- celular
  ctx = await browser.newContext({ ...devices['iPhone 13'], locale: 'pt-BR' });
  page = await ctx.newPage();
  await shot(page, '13-celular-home', '/', { espera: 2000 });
  await shot(page, '14-celular-produto', link, { espera: 1500 });
  await ctx.close();

  // ---------------- admin liga os cupons e cria um cupom de parceiro
  {
    const c0 = await browser.newContext(desk);
    const a0 = await c0.newPage();
    await login(a0, 'admin', '1234');
    await a0.goto(BASE + '/admin/configuracoes?secao=cupons');
    await a0.evaluate(() => { const i = document.querySelector('input[name=ligado]'); i.checked = true; i.form.requestSubmit(); });
    await a0.waitForLoadState('networkidle');
    await a0.goto(BASE + '/admin/configuracoes?secao=cupons');
    await a0.fill('#cupCodigo', 'PARCEIRO10');
    await a0.fill('#cupParceiro', '@influenciadora');
    await a0.fill('#cupValor', '10');
    await a0.fill('#cupComissao', '5');
    await a0.fill('#cupLimite', '100');
    await enviar(a0, 'form.cup-form').catch(e => log('cupom falhou', e.message));
    await c0.close();
  }

  // ---------------- cliente: compra completa
  ctx = await browser.newContext(desk);
  page = await ctx.newPage();
  await login(page, 'user', '1234');
  // acha um item com estoque
  let checkoutOk = false;
  let itemAchado = '';
  for (let id = 1; id <= 40 && !checkoutOk; id++) {
    for (const t of ['M', 'G', 'P', 'GG', '40', '42', 'U', 'UNICO']) {
      await page.goto(`${BASE}/checkout?item=${id}:${t}:1`);
      if (await page.locator('form.checkout-grid').count() && (await page.locator('.checkout-item-aviso').count()) === 0
          && (await page.locator('.checkout-alerta-titulo').count()) === 0) { checkoutOk = true; itemAchado = `${id}:${t}:1`; log('item', id, t); break; }
    }
  }
  log('checkout encontrado:', checkoutOk);
  await page.goto(`${BASE}/checkout?item=${itemAchado}&cupom=PARCEIRO10`);
  const preencher = async (n, v) => { const l = page.locator(`[name=${n}]`).first(); if (await l.count()) await l.fill(v).catch(() => {}); };
  await preencher('nome', 'Cliente Demonstração');
  await preencher('cpf', '529.982.247-25');
  await preencher('telefone', '(51) 99999-9999');
  await preencher('cep', '01310-100');
  await page.waitForTimeout(1500);
  await preencher('endereco', 'Avenida Paulista');
  await preencher('numero', '1000');
  await preencher('bairro', 'Bela Vista');
  await preencher('cidade', 'São Paulo');
  await page.locator('[name=uf]').first().selectOption('SP').catch(() => preencher('uf', 'SP'));
  await page.waitForTimeout(1500);
  await page.locator('input[name=formaPagamento][value=PIX]').check({ force: true }).catch(() => {});
  if (await page.locator('input[name=servicoFrete]').count()) await page.locator('input[name=servicoFrete]').first().check({ force: true }).catch(() => {});
  await shot(page, '15-checkout', null, { full: true, espera: 1500 });
  await page.locator('aside.checkout-resumo').screenshot({ path: `${OUT}/15c-checkout-cupom.png` }).catch(e => log('FALHOU 15c', e.message));
  await enviar(page, 'form.checkout-grid').catch(e => log('checkout falhou', e.message));
  if (page.url().includes('/checkout')) {
    log('ERROS DO CHECKOUT:', await page.locator('.campo-erro, [role=alert], .cadastro-alerta').allInnerTexts());
    await shot(page, '15b-checkout-erro', null, { full: true });
    // segunda tentativa com os campos de novo (o ViaCEP pode ter sobrescrito algo)
    await preencher('cpf', '529.982.247-25'); await preencher('telefone', '(51) 99999-9999'); await preencher('numero', '1000');
    await preencher('nome', 'Cliente Demonstração');
    await page.locator('input[name=formaPagamento][value=PIX]').check({ force: true }).catch(() => {});
    await enviar(page, 'form.checkout-grid').catch(e => log('checkout falhou 2', e.message));
    if (page.url().includes('/checkout')) log('ERROS 2:', await page.locator('.campo-erro, [role=alert], .cadastro-alerta').allInnerTexts());
  }
  const urlPedido = page.url();
  log('pedido:', urlPedido);
  await shot(page, '16-pedido-confirmado', null, { full: true });
  const pedidoId = (urlPedido.match(/\/pedido\/(\d+)/) || [])[1];
  await shot(page, '17-meus-pedidos', '/meus-pedidos');
  await shot(page, '18-carteira-cashback', '/carteira', { full: true });
  await shot(page, '19-perfil', '/perfil', { full: true });
  await shot(page, '20-favoritos', '/favoritos');
  await shot(page, '40-acesso-negado', '/admin/dashboard', { espera: 1200 });

  // ---------------- admin avança o pedido
  const actx = await browser.newContext(desk);
  const ap = await actx.newPage();
  await login(ap, 'admin', '1234');
  await shot(ap, '21-admin-dashboard', '/admin/dashboard', { full: true, espera: 1500 });
  await shot(ap, '22-admin-pedidos', '/admin/pedidos');
  await ap.goto(BASE + '/admin/pedidos');
  const hrefs = await ap.locator('a[href^="/admin/pedidos/"]').evaluateAll(as => as.map(a => a.getAttribute('href')));
  const codHref = hrefs.find(h => /\/admin\/pedidos\/[A-Z]{2}-/i.test(h)) || hrefs.find(h => !h.includes('buscar')) || null;
  log('pedido admin:', codHref);
  if (codHref) {
    for (const st of ['PAGO', 'EM_SEPARACAO', 'SEPARADO', 'ENVIADO', 'ENTREGUE']) {
      await ap.goto(BASE + codHref);
      await ap.selectOption('#status', st).catch(() => {});
      if (st === 'ENVIADO') await ap.fill('#codigoRastreio', 'AA123456789BR').catch(() => {});
      await enviar(ap, `form[action$="/atualizar"]:has(#status)`).catch(e => log('status falhou', st, e.message));
      if (st === 'PAGO') {
        await ap.goto(BASE + codHref);
        if (await ap.locator('form[action$="/nota-fiscal"]').count()) await enviar(ap, 'form[action$="/nota-fiscal"]').catch(() => {});
      }
    }
    await shot(ap, '23-admin-pedido-detalhes', codHref, { full: true });
    await shot(ap, '24-nota-fiscal-simulada', codHref + '/nota-fiscal/simulada', { full: true });
  }
  // cliente pede troca
  if (pedidoId) {
    await page.goto(`${BASE}/pedido/${pedidoId}`);
    if (await page.locator('#motivoDevolucao').count()) {
      await page.fill('#motivoDevolucao', 'A camiseta ficou grande, quero trocar pelo tamanho P.');
      await page.locator('#devolucao').scrollIntoViewIfNeeded();
      await page.locator('#devolucao').screenshot({ path: `${OUT}/25a-cliente-pede-troca.png` }).catch(e => log('FALHOU 25a', e.message));
      await enviar(page, 'form[action$="/devolucao"]').catch(() => {});
    }
    await shot(page, '25-pedido-entregue-troca', `/pedido/${pedidoId}`, { full: true });
  }
  // avaliação: o pedido entregue libera avaliar o produto; o admin aprova e a nota real aparece
  try {
    const prodId = itemAchado.split(':')[0];
    await page.goto(`${BASE}/detalhes/${prodId}`);
    if (await page.locator('form.avaliar-form').count()) {
      await page.locator('label[for=nota5]').click();
      await page.fill('#avaliarComentario', 'Caimento perfeito e tecido grosso. Chegou antes do prazo!');
      await page.locator('#avaliacoes').scrollIntoViewIfNeeded();
      await page.locator('#avaliacoes').screenshot({ path: `${OUT}/41a-cliente-avalia.png` }).catch(e => log('FALHOU 41a', e.message));
      await enviar(page, 'form.avaliar-form');
      await shot(ap, '42-admin-avaliacoes', '/admin/avaliacoes');
      await enviar(ap, 'form[action$="/aprovar"]').catch(e => log('FALHOU aprovar', e.message));
      await page.goto(`${BASE}/detalhes/${prodId}#avaliacoes`);
      await page.waitForTimeout(1500);
      await page.locator('#avaliacoes').scrollIntoViewIfNeeded().catch(() => {});
      await page.waitForTimeout(800);
      await page.screenshot({ path: `${OUT}/41d-avaliacao-tela.png` }).catch(() => {});
      await page.locator('#avaliacoes').screenshot({ path: `${OUT}/41b-avaliacao-publicada.png` }).catch(e => log('FALHOU 41b', e.message));
      await page.locator('.detalhes-info, .detalhes-box').first().screenshot({ path: `${OUT}/41c-produto-com-nota.png` }).catch(e => log('FALHOU 41c', e.message));
    } else { log('sem formulário de avaliação'); }
  } catch (e) { log('FALHOU avaliacao', e.message); }
  if (codHref) {
    await ap.goto(BASE + codHref);
    await ap.locator('#devolucao').screenshot({ path: `${OUT}/26-admin-troca-devolucao.png` }).catch(e => log('FALHOU 26', e.message));
    await ap.locator('#nota-fiscal').screenshot({ path: `${OUT}/26b-admin-nota-fiscal.png` }).catch(e => log('FALHOU 26b', e.message));
  }
  // segundo pedido, parado em separação, para a tela do separador não ficar vazia
  try {
    await page.goto(`${BASE}/checkout?item=${itemAchado}`);
    await preencher('nome', 'Maria Exemplo'); await preencher('cpf', '529.982.247-25'); await preencher('telefone', '(51) 98888-7777');
    await preencher('cep', '90010-000'); await page.waitForTimeout(1500);
    await preencher('endereco', 'Rua dos Andradas'); await preencher('numero', '100'); await preencher('bairro', 'Centro');
    await preencher('cidade', 'Porto Alegre'); await page.locator('[name=uf]').first().selectOption('RS').catch(() => {});
    await page.locator('input[name=formaPagamento][value=PIX]').check({ force: true }).catch(() => {});
    await enviar(page, 'form.checkout-grid');
    await ap.goto(BASE + '/admin/pedidos');
    const hs = await ap.locator('a[href^="/admin/pedidos/"]').evaluateAll(as => as.map(a => a.getAttribute('href')));
    const novo = hs.find(h => /\/admin\/pedidos\/[A-Z]{2}-/i.test(h) && h !== codHref);
    for (const st of ['PAGO', 'EM_SEPARACAO']) {
      await ap.goto(BASE + novo); await ap.selectOption('#status', st);
      await enviar(ap, `form[action$="/atualizar"]:has(#status)`);
    }
    log('segundo pedido', novo);
    await shot(ap, '27b-admin-separacao-detalhe', novo.replace('/admin/pedidos/', '/admin/separacao/pedido/'), { full: true });
  } catch (e) { log('FALHOU segundo pedido', e.message); }
  await shot(ap, '27-admin-separacao', '/admin/separacao', { espera: 2000 });
  await shot(ap, '28-admin-produtos', '/admin/produto/listar');
  await shot(ap, '29-admin-produto-cadastro', '/admin/produto/cadastrar', { full: true });
  await shot(ap, '30-admin-usuarios', '/admin/usuarios');
  await shot(ap, '31-admin-pix-cashback-emails', '/admin/comercial', { full: true });
  await shot(ap, '32-admin-auditoria', '/admin/historico');
  await ap.goto(BASE + '/admin/dashboard');
  await ap.locator('#cupons').screenshot({ path: `${OUT}/21b-dashboard-cupons.png` }).catch(e => log('FALHOU 21b', e.message));
  await shot(ap, '38-admin-config-cupons', '/admin/configuracoes?secao=cupons', { full: true });
  await ap.goto(BASE + '/admin/configuracoes?secao=cupons');
  const ed = await ap.locator('a:has-text("Editar e ver pedidos")').first().getAttribute('href').catch(() => null);
  if (ed) {
    await ap.goto(BASE + ed);
    await ap.locator('.cup-pedidos').screenshot({ path: `${OUT}/39-cupom-pedidos.png` }).catch(e => log('FALHOU 39', e.message));
  }
  await shot(ap, '33-admin-config-aparencia', '/admin/configuracoes?secao=aparencia', { full: true });
  await shot(ap, '34-admin-config-frete', '/admin/configuracoes?secao=frete', { full: true });
  await shot(ap, '35-admin-config-campanhas', '/admin/configuracoes?secao=campanhas', { full: true });
  await shot(ap, '36-admin-config-textos', '/admin/configuracoes?secao=textos');
  // novidades de 06/12: busca corrigida, Novo + Complete o look, avise-me, páginas de erro, painel
  try {
    await shot(ap, '50-config-recursos-parcelamento', '/admin/configuracoes?secao=recursos', { full: true });
    await shot(ap, '48-admin-acoes', '/admin/acoes');
    await ap.goto(BASE + '/admin/dashboard');
    await ap.locator('section:has(h2:has-text("Estoque baixo"))').first().screenshot({ path: `${OUT}/49-dashboard-estoque-baixo.png` }).catch(e => log('FALHOU 49', e.message));
    for (const c of ['400', '401', '403', '404', '405', '413', '500']) {
      await shot(ap, `47-erro-${c}`, `/admin/previa-erro/${c}`, { espera: 600 });
    }
  } catch (e) { log('FALHOU painel novo', e.message); }
  try {
    const vctx = await browser.newContext(desk);
    const vp = await vctx.newPage();
    await vp.goto(BASE + '/home?busca=moleton'); await vp.waitForTimeout(1200);
    await vp.locator('.busca-corrigida').scrollIntoViewIfNeeded().catch(() => {});
    await vp.evaluate(() => window.scrollBy(0, -120)); await vp.waitForTimeout(600);
    await vp.screenshot({ path: `${OUT}/45-busca-corrigida.png` });
    const r404 = await vp.goto(BASE + '/pagina-que-nao-existe');
    const h404 = await r404.text();
    log('404 status', r404.status(), 'ctype', r404.headers()['content-type'], 'csp', r404.headers()['content-security-policy']);
    log('404 head', h404.slice(0, 2500).replace(/\s+/g, ' '));
    const css = await vp.evaluate(() => Array.from(document.styleSheets).map(s => s.href + ' regras=' + (() => { try { return s.cssRules.length; } catch (e) { return 'x'; } })()));
    log('404 folhas', JSON.stringify(css));
        await shot(vp, '46-erro-404-real', '/pagina-que-nao-existe', { espera: 800 });
    await vp.goto(BASE + '/home?busca=Nature Cards');
    const ln = await vp.locator('a[href^="/detalhes/"]').first().getAttribute('href').catch(() => null);
    if (ln) {
      await shot(vp, '44-produto-novo', ln, { espera: 1500 });
      await vp.locator('section.container-produtos').first().scrollIntoViewIfNeeded().catch(() => {});
      await vp.waitForTimeout(1200);
      await vp.locator('section.container-produtos').first().screenshot({ path: `${OUT}/44b-complete-o-look.png` }).catch(e => log('FALHOU 44b', e.message));
    }
    for (let id = 1; id <= 60; id++) {
      await vp.goto(`${BASE}/detalhes/${id}`);
      if (await vp.locator('#avise-me').count()) {
        await vp.locator('#aviseEmail').fill('cliente@exemplo.com');
        await vp.locator('#avise-me').scrollIntoViewIfNeeded();
        await vp.locator('.detalhes-info, .detalhes-box').first().screenshot({ path: `${OUT}/43-avise-me.png` }).catch(e => log('FALHOU 43', e.message));
        log('avise-me no produto', id);
        break;
      }
    }
    await vctx.close();
  } catch (e) { log('FALHOU visitante novo', e.message); }
  // separador
  const sctx = await browser.newContext(desk);
  const sp = await sctx.newPage();
  await login(sp, 'separador', '1234');
  await shot(sp, '37-separador', '/admin/separacao', { espera: 2000 });
  await browser.close();
})();
