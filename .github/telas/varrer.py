"""Abre as telas do ELS em 390x844 (celular), anota quem estoura a largura e tira print. Uso só no CI."""
import json, re, sys
from urllib.parse import urljoin, urlparse
from playwright.sync_api import sync_playwright

BASE = "http://localhost:8080"
PULA = re.compile(r"logout|sair|excluir|apagar|remover|delete|/api/|\.(png|jpe?g|webp|pdf|csv|xml|zip)$|/nota-fiscal/|/danfe|exportar|download", re.I)
LIMITE = int(sys.argv[1]) if len(sys.argv) > 1 else 80

ESTOURO = """() => {
  const w = document.documentElement.clientWidth;
  const fora = [];
  for (const el of document.querySelectorAll('body *')) {
    const r = el.getBoundingClientRect();
    if (r.width === 0 || r.height === 0) continue;
    let fixo = el; while (fixo && fixo !== document.body && getComputedStyle(fixo).position !== 'fixed') fixo = fixo.parentElement;
    if (fixo && fixo !== document.body) { const rf = fixo.getBoundingClientRect(); if (rf.left >= w - 1 || rf.right <= 1 || getComputedStyle(fixo).visibility === 'hidden') continue; }
    if (r.right > w + 1) {
      let p = el.parentElement, cortado = false;
      while (p && p !== document.body) { const s = getComputedStyle(p); if (/(hidden|auto|scroll|clip)/.test(s.overflowX)) { cortado = true; break; } p = p.parentElement; }
      if (!cortado) fora.push((el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') + (el.className && typeof el.className === 'string' ? '.' + el.className.trim().split(/\\s+/).slice(0,3).join('.') : '')) + ' +' + Math.round(r.right - w) + 'px');
    }
  }
  const pequenos = [];
  for (const el of document.querySelectorAll('a, button, input:not([type=hidden]), select, textarea, [role=button]')) {
    const r = el.getBoundingClientRect(); const st = getComputedStyle(el);
    if (r.width === 0 || r.height === 0 || st.visibility === 'hidden' || r.left >= w) continue;
    if (r.height < 30 && r.width < 200 && !el.closest('p, li p, .rodape, footer')) pequenos.push(el.tagName.toLowerCase() + (el.className && typeof el.className === 'string' ? '.' + el.className.trim().split(/\s+/)[0] : '') + ' ' + Math.round(r.width) + 'x' + Math.round(r.height));
  }
  let letraMiuda = 0;
  for (const el of document.querySelectorAll('body *')) { if (el.children.length === 0 && el.textContent.trim() && parseFloat(getComputedStyle(el).fontSize) < 11 && el.getBoundingClientRect().width > 0) letraMiuda++; }
  return { scroll: document.documentElement.scrollWidth, largura: w, fora: [...new Set(fora)].slice(0, 12), pequenos: [...new Set(pequenos)].slice(0, 8), letraMiuda };
}"""

def varrer(pg, inicio, prefixo, saida):
    fila, vistos = list(inicio), set()
    while fila and len(vistos) < LIMITE:
        url = fila.pop(0)
        chave = urlparse(url)._replace(fragment="").geturl()
        caminho = urlparse(chave).path
        # uma amostra por "tipo" de rota com id numérico
        tipo = re.sub(r"/\d+", "/N", caminho) + ("?" + urlparse(chave).query.split("&")[0] if urlparse(chave).query else "")
        if tipo in vistos or PULA.search(chave):
            continue
        vistos.add(tipo)
        try:
            pg.goto(chave, wait_until="networkidle", timeout=20000)
        except Exception as e:
            saida.append({"url": chave, "erro": str(e)[:120]}); continue
        info = pg.evaluate(ESTOURO)
        nome = prefixo + re.sub(r"[^a-z0-9]+", "-", tipo.lower()).strip("-")[:60] or prefixo + "raiz"
        pg.screenshot(path=f"prints/{nome}.jpg", full_page=True, type="jpeg", quality=45)
        saida.append({"url": chave, "print": nome, **info})
        for a in pg.eval_on_selector_all("a[href]", "els => els.map(e => e.href)"):
            if a.startswith(BASE) and not PULA.search(a):
                fila.append(a)

def entrar(pg, usuario):
    pg.goto(BASE + "/login")
    pg.fill("input[name=username]", usuario)
    pg.fill("input[name=password]", "1234")
    pg.click("form button[type=submit], form input[type=submit]")
    pg.wait_for_load_state("networkidle")

saida = []
with sync_playwright() as p:
    nav = p.chromium.launch()
    ctx = lambda: nav.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=1, is_mobile=True, has_touch=True)
    pg = ctx().new_page()
    varrer(pg, [BASE + "/home", BASE + "/login", BASE + "/criar-conta", BASE + "/pagina-que-nao-existe"], "v-", saida)
    pg = ctx().new_page(); entrar(pg, "user")
    varrer(pg, [BASE + "/home", BASE + "/perfil", BASE + "/meus-pedidos", BASE + "/carteira", BASE + "/checkout"], "u-", saida)
    pg = ctx().new_page(); entrar(pg, "admin")
    varrer(pg, [BASE + "/admin"], "a-", saida)
    nav.close()
json.dump(saida, open("prints/relatorio.json", "w"), ensure_ascii=False, indent=1)
ruins = [s for s in saida if s.get("scroll", 0) > s.get("largura", 9999) or s.get("fora") or s.get("pequenos") or s.get("letraMiuda")]
print(f"{len(saida)} telas, {len(ruins)} com estouro")
for s in ruins:
    print(s["url"], s.get("print"), "scroll", s.get("scroll"), "fora", s.get("fora"), "toque<30px", s.get("pequenos"), "letra<11px", s.get("letraMiuda"))
