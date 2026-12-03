/* Carteira: pede confirmação antes de remover um cartão salvo (formulários com data-confirmar). */
(() => {
    document.querySelectorAll('form[data-confirmar]').forEach((form) => {
        form.addEventListener('submit', (e) => {
            if (!window.confirm(form.dataset.confirmar)) e.preventDefault();
        });
    });
})();
