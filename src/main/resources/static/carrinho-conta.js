// Carrinho na conta: para quem está logado, o carrinho do navegador (localStorage) é juntado com o salvo no
// servidor ao abrir a página e salvo de novo a cada mudança. Assim o mesmo carrinho aparece no celular e no computador.
// O servidor guarda só produto/tamanho/quantidade e devolve nome, preço e foto atuais.
(() => {
    const alvo = document.getElementById("carrinhoConta");
    if (!alvo || window.__carrinhoContaIniciado) return;
    window.__carrinhoContaIniciado = true;

    const CHAVE = "estilo_london_carrinho_v1";
    const url = alvo.getAttribute("data-url");
    const cabecalho = alvo.getAttribute("data-csrf-header");
    const token = alvo.getAttribute("data-csrf");
    let sincronizando = false;
    let timer = null;

    const lerLocal = () => {
        try {
            const v = JSON.parse(localStorage.getItem(CHAVE) || "[]");
            return Array.isArray(v) ? v : [];
        } catch {
            return [];
        }
    };
    const chave = (i) => String(i.id) + "__" + String(i.tamanho || "UNICO").toUpperCase();
    const minimo = (lista) => lista.map((i) => ({ id: i.id, tamanho: i.tamanho, quantidade: i.quantidade }));

    function enviar(lista) {
        const h = { "Content-Type": "application/json" };
        if (cabecalho && token) h[cabecalho] = token;
        return fetch(url, { method: "POST", headers: h, credentials: "same-origin", body: JSON.stringify(minimo(lista)) })
            .then((r) => (r.ok ? r.json() : null))
            .catch(() => null);
    }

    function gravarLocal(lista) {
        sincronizando = true;
        try {
            localStorage.setItem(CHAVE, JSON.stringify(lista));
            window.dispatchEvent(new CustomEvent("carrinho:recarregar"));
        } finally {
            sincronizando = false;
        }
    }

    // 1) Ao abrir: junta o que está no navegador com o que está na conta (fica a maior quantidade de cada item)
    fetch(url, { credentials: "same-origin", headers: { Accept: "application/json" } })
        .then((r) => (r.ok ? r.json() : null))
        .then((servidor) => {
            if (!Array.isArray(servidor)) return;
            const local = lerLocal();
            const mapa = new Map();
            servidor.forEach((i) => mapa.set(chave(i), i));
            let mudou = false;
            local.forEach((i) => {
                const k = chave(i);
                const s = mapa.get(k);
                if (!s) {
                    mapa.set(k, i);
                    mudou = true;
                } else if (Number(i.quantidade) > Number(s.quantidade)) {
                    mapa.set(k, Object.assign({}, s, { quantidade: i.quantidade }));
                    mudou = true;
                }
            });
            const juntos = Array.from(mapa.values());
            if (mudou) {
                enviar(juntos).then((oficial) => gravarLocal(Array.isArray(oficial) ? oficial : juntos));
            } else if (servidor.length !== local.length || servidor.some((s) => !local.find((l) => chave(l) === chave(s)))) {
                gravarLocal(servidor);
            }
        })
        .catch(() => {});

    // 2) A cada mudança no carrinho (adicionar, remover, limpar, comprar), salva na conta
    window.addEventListener("carrinho:alterado", () => {
        if (sincronizando) return;
        clearTimeout(timer);
        timer = setTimeout(() => enviar(lerLocal()), 500);
    });
})();
