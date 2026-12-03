# Cartões salvos na carteira

O cliente guarda um ou mais cartões de crédito em **/carteira** e escolhe um deles (ou o cartão *padrão*, já
pré-selecionado) no **/checkout**.

## Segurança (regra principal)
- A loja **nunca** guarda número completo nem CVV. O Asaas valida o cartão e devolve um **token** (tokenização,
  `POST /creditCard/tokenizeCreditCard`); a tabela `cartao_salvo` guarda só: token, bandeira, 4 últimos dígitos, nome
  impresso, validade (para avisar vencimento) e se é o padrão.
- O token só funciona para cobranças do **cliente Asaas da própria conta**. Por isso cada conta tem um cliente fixo no
  Asaas (`externalReference = NAZO-USR-<id do usuário>`), usado para guardar o cartão e para cobrar com ele. As demais
  formas de pagamento seguem com o cliente por pedido (`NAZO-<código do pedido>`).
- Pagar com cartão salvo **não pede CVV**: só o token e o IP do comprador vão ao Asaas (`payWithCreditCard` com
  `creditCardToken`).
- O servidor sempre busca o cartão **pelo dono** (`findByIdAndUsuarioId`); o id que vem da tela nunca é confiado sozinho.
  Cartão vencido é recusado no servidor antes de chamar o Asaas.
- Nada de cartão digitado volta para a tela nem vai para log (`DadosCartao.toString` e `CartaoSalvo.toString` não mostram
  número, CVV nem token).
- Limite de **5 cartões por conta** (`CartaoSalvoService.LIMITE`) e cartão repetido (mesma bandeira, final e validade) é barrado.

## Fluxo
1. **/carteira → Meus cartões → Adicionar cartão**: `POST /carteira/cartoes` valida os campos (Luhn, validade, CVV), exige
   perfil completo (CPF, e-mail, telefone, CEP e número — o Asaas pede esses dados do titular), tokeniza e grava.
   O primeiro cartão vira padrão; nos demais há a opção "Usar como cartão padrão".
2. **Tornar padrão** (`POST /carteira/cartoes/{id}/padrao`) e **Remover** (`POST /carteira/cartoes/{id}/remover`).
   Remover o padrão passa o padrão para o cartão mais antigo que sobrar. A remoção é só local (o token deixa de ser usado).
3. **/checkout** com "Cartão de crédito": lista os cartões salvos (padrão marcado, vencidos desabilitados) e a opção
   "Usar outro cartão" (campos de sempre). Com um cartão salvo escolhido, número/validade/CVV nem são enviados
   (`js/cartao-salvo.js`). O servidor cobra por `PagamentoAsaasService.pagarComCartaoSalvo`.
4. Cartão recusado: o pedido segue aguardando pagamento e a tela do pedido mostra o motivo e o formulário de cartão digitado.

## Observações
- A carteira passou a abrir mesmo com o **cashback desligado** (só os cartões aparecem); o link "Minha carteira" no menu
  deixou de depender do cashback. Saldo e histórico continuam só com o cashback ligado (ou para o ADMIN).
- Sem o Asaas configurado (`asaas.enabled` + API key) a lista de cartões aparece, mas adicionar fica indisponível e o
  checkout não oferece cartões salvos.
- A tela do pedido (`/pedido/{id}`, nova tentativa após recusa) continua só com cartão digitado.
- **Produção (ddl-auto=validate):** rodar `sql/cartao-salvo-postgresql.sql` (também em `SQL-PRODUCAO.sql`) antes de publicar.
- Atualizar a política de privacidade se ela citar que dados de cartão não são guardados: agora ficam token e 4 últimos dígitos.

## Arquivos
`model/CartaoSalvo`, `repository/CartaoSalvoRepository`, `service/CartaoSalvoService`, `service/CartaoSalvoException`,
`GatewayPagamento` (`tokenizarCartao`, `pagarComCartaoSalvo`), `AsaasClient`, `PagamentoAsaasService`,
`CarteiraController`, `CheckoutController`, `templates/carteira.html`, `templates/checkout.html`,
`static/js/cartao-salvo.js`, `static/js/carteira-cartoes.js`, `static/css/site.css`.
