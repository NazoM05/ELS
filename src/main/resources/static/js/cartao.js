/*
 * Campos do cartão de crédito: máscara e conferência rápida no navegador.
 * Nada aqui envia o cartão para outro lugar: os dados vão só no formulário da própria loja (POST protegido por CSRF),
 * e o servidor confere tudo de novo antes de falar com o Asaas. O cartão nunca é guardado nem devolvido à tela.
 */
(() => {
    const numero = document.getElementById('cartaoNumero');
    const validade = document.getElementById('cartaoValidade');
    const cvv = document.getElementById('cartaoCvv');
    const bandeira = document.getElementById('cartaoBandeira');
    if (!numero) return;

    const digitos = (v) => (v || '').replace(/\D/g, '');

    const luhn = (n) => {
        let soma = 0, dobrar = false;
        for (let i = n.length - 1; i >= 0; i--) {
            let d = Number(n[i]);
            if (dobrar) { d *= 2; if (d > 9) d -= 9; }
            soma += d;
            dobrar = !dobrar;
        }
        return soma % 10 === 0;
    };

    const detectarBandeira = (n) => {
        if (/^4/.test(n)) return 'Visa';
        if (/^(5[1-5]|2(2[2-9]|[3-6]|7[01]|720))/.test(n)) return 'Mastercard';
        if (/^3[47]/.test(n)) return 'Amex';
        if (/^(606282|3841)/.test(n)) return 'Hipercard';
        if (/^(401178|401179|431274|438935|451416|457393|457631|457632|504175|506699|5067|509|627780|636297|636368|650|6516|6550)/.test(n)) return 'Elo';
        if (/^3(0[0-5]|[68])/.test(n)) return 'Diners';
        return '';
    };

    // Número em grupos de 4 (Amex: 4-6-5)
    numero.addEventListener('input', () => {
        const d = digitos(numero.value).slice(0, 19);
        const marca = detectarBandeira(d);
        if (bandeira) bandeira.textContent = marca;
        numero.value = marca === 'Amex'
            ? [d.slice(0, 4), d.slice(4, 10), d.slice(10, 15)].filter(Boolean).join(' ')
            : d.replace(/(\d{4})(?=\d)/g, '$1 ');
    });

    // Validade MM/AA
    validade?.addEventListener('input', () => {
        let d = digitos(validade.value).slice(0, 4);
        if (d.length === 1 && Number(d) > 1) d = '0' + d;
        validade.value = d.length > 2 ? `${d.slice(0, 2)}/${d.slice(2)}` : d;
    });

    cvv?.addEventListener('input', () => { cvv.value = digitos(cvv.value).slice(0, 4); });

    // Revela o CVV apenas durante a digitação; o valor continua sendo enviado
    // pelo formulário protegido e nunca é persistido na carteira.
    const alternarCvv = document.querySelector('[data-cvv-toggle]');
    alternarCvv?.addEventListener('click', () => {
        if (!cvv) return;
        const mostrar = cvv.type === 'password';
        cvv.type = mostrar ? 'text' : 'password';
        alternarCvv.setAttribute('aria-pressed', mostrar ? 'true' : 'false');
        alternarCvv.setAttribute('aria-label', mostrar ? 'Ocultar código de segurança' : 'Mostrar código de segurança');
        cvv.focus();
    });

    // Aviso imediato ao sair do campo (o servidor decide de verdade ao enviar)
    const avisar = (campo, mensagem) => {
        const caixa = campo.closest('.cadastro-campo');
        let p = caixa.querySelector('.campo-erro-js');
        if (!mensagem) { p?.remove(); campo.removeAttribute('aria-invalid'); return; }
        if (!p) {
            p = document.createElement('p');
            p.className = 'campo-erro campo-erro-js';
            p.setAttribute('role', 'alert');
            caixa.append(p);
        }
        p.textContent = mensagem;
        campo.setAttribute('aria-invalid', 'true');
    };
    const conferirNumero = () => {
        const d = digitos(numero.value);
        avisar(numero, d && (d.length < 13 || !luhn(d)) ? 'Número de cartão inválido.' : '');
    };
    const conferirValidade = () => {
        const d = digitos(validade?.value);
        if (!d) return avisar(validade, '');
        const mes = Number(d.slice(0, 2)), ano = 2000 + Number(d.slice(2, 4));
        const agora = new Date();
        const vencido = ano < agora.getFullYear() || (ano === agora.getFullYear() && mes < agora.getMonth() + 1);
        avisar(validade, d.length < 4 || mes < 1 || mes > 12 || vencido ? 'Validade inválida ou cartão vencido.' : '');
    };
    numero.addEventListener('blur', conferirNumero);
    validade?.addEventListener('blur', conferirValidade);

    // Impede o envio com cartão visivelmente inválido (o botão não fica preso: só a conferência é refeita)
    const form = numero.closest('form');
    form?.addEventListener('submit', (e) => {
        if (numero.disabled) return; // outra forma de pagamento escolhida
        conferirNumero();
        conferirValidade();
        const nomeCampo = document.getElementById('cartaoNome');
        if (nomeCampo && nomeCampo.value.trim().length < 3) avisar(nomeCampo, 'Informe o nome como está impresso no cartão.');
        else if (nomeCampo) avisar(nomeCampo, '');
        if (cvv && (cvv.value.length < 3)) avisar(cvv, 'Código de segurança inválido.'); else if (cvv) avisar(cvv, '');
        if (form.querySelector('.campo-erro-js')) {
            e.preventDefault();
            e.stopImmediatePropagation();
            form.querySelector('.campo-erro-js').closest('.cadastro-campo').querySelector('input')?.focus();
        }
    }, true);
})();
