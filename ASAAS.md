# Integração Asaas — Nazo Moçambique

A integração utiliza exclusivamente o Asaas para Pix dinâmico. O ambiente padrão é o Sandbox; nenhum pagamento real é processado enquanto `ASAAS_ENABLED=false` ou enquanto forem usadas as credenciais Sandbox.

## Variáveis de ambiente

Copie `.env.example` para seu ambiente de execução e configure:

- `ASAAS_ENABLED=true`
- `ASAAS_BASE_URL=https://api-sandbox.asaas.com/v3`
- `ASAAS_API_KEY`: chave API gerada no painel Sandbox.
- `ASAAS_WEBHOOK_TOKEN`: token aleatório entre 32 e 255 caracteres, sem espaços. Não use a API Key como token do webhook.
- `ASAAS_PIX_EXPIRACAO_MINUTOS=60` (prazo de contingência usado se a API não informar expiração).

Não versione `.env`, API Keys ou tokens.

## Webhook

Depois de publicar a aplicação em HTTPS, cadastre `https://SEU-DOMINIO/webhooks/asaas` no painel Sandbox. Configure o mesmo token em `ASAAS_WEBHOOK_TOKEN` e habilite pelo menos `PAYMENT_CONFIRMED`, `PAYMENT_RECEIVED` e `PAYMENT_REFUNDED`. O Asaas envia o token no header `asaas-access-token`.

Camadas de proteção do endpoint (2026-12-01):

1. `AsaasWebhookTokenFilter` confere o token **antes** de o corpo ser lido (comparação em tempo constante; sem token de 32+ caracteres configurado, nada é aceito) e recusa corpo declarado acima de 64 KB (413). Quem não tem o token recebe 401 sem que o JSON seja processado.
2. `AsaasWebhookController` confere o token de novo, aceita só ids de cobrança no formato de identificador (letras, números, `_` e `-`, até 64) e ignora eventos que não mudam pedido.
3. O aviso nunca é prova de pagamento: o serviço consulta a cobrança na API do Asaas e só `RECEIVED`/`CONFIRMED` com valor igual ao do pedido o marcam como pago.
4. Aviso repetido não repete nada (cashback tem referência única). Uma segunda cobrança aprovada para um pedido que já estava pago não troca a cobrança de referência do pedido; fica um aviso único no histórico para a equipe estornar no Asaas.

O endpoint consulta a cobrança diretamente na API antes de alterar o pedido. Só aceita status `CONFIRMED` ou `RECEIVED`, confere o valor e a referência externa do pedido, e evita creditar cashback duas vezes. O pedido cancelado não é reaberto; se houver recebimento posterior, o sistema solicita estorno.

## Plano B: sincronização do status (quando o aviso do webhook não chega)

Além do webhook, o sistema confere o pagamento direto na API do Asaas, só para pedidos Pix em "Aguardando pagamento" que já têm cobrança:

- Ao abrir `/pedido/{id}` e a cada consulta de `/pedido/{id}/status` (a tela consulta a cada 5 s), no máximo uma ida ao Asaas por pedido a cada 15 s.
- A tarefa agendada `SincronizacaoPagamentosJob` roda a cada 2 minutos (`asaas.sincronizacao-intervalo-ms` muda o intervalo) para os pedidos pendentes das últimas 24 h. Ela é a única tarefa agendada desse tipo (antes o `PagamentoAsaasService` tinha uma segunda, e cada cobrança era consultada duas vezes por ciclo). Limite conhecido: um boleto ou cartão pago depois de 24 h, com o aviso do webhook perdido, só é confirmado quando o cliente abre o pedido; ver Fase 3 do plano em `AGENTS.md`.

Se o Asaas não responder, o pedido mantém o status do banco e nada quebra. A confirmação usa a mesma regra do webhook (consulta a cobrança, confere valor e referência, não repete cashback), então os dois caminhos podem coexistir.

## Fluxo Pix

1. O sistema cadastra o cliente no Asaas.
2. Cria uma cobrança `billingType=PIX` com valor e referência do pedido.
3. Consulta `/payments/{id}/pixQrCode` para obter imagem Base64 e Pix Copia e Cola.
4. O webhook recebe eventos e consulta `/payments/{id}` para confirmar a situação.

## Fluxo cartão de crédito (campos no checkout)

O cartão é pago direto na API do Asaas, sem página hospedada:

1. No checkout, ao escolher "Cartão de crédito", aparecem os campos número, nome impresso, validade (MM/AA) e CVV (`fragments/cartao.html` + `static/js/cartao.js`). Só é aceito pagamento à vista, no valor total do pedido.
2. `POST /checkout` confere os campos do cartão (`DadosCartao.validar()`: Luhn, validade, CVV) **antes** de gravar o pedido. Com erro, a tela volta com as mensagens e o cliente digita o cartão de novo (a tela nunca devolve os dados do cartão).
3. `PagamentoAsaasService.pagarComCartao` cria/reaproveita o cliente e a cobrança `billingType=CREDIT_CARD` (mesma lógica do boleto) e chama `POST /payments/{id}/payWithCreditCard` com `creditCard`, `creditCardHolderInfo` (nome, e-mail, CPF, CEP, número, telefone) e `remoteIp`.
4. Aprovado (`CONFIRMED`): o serviço confirma pela mesma regra do webhook (consulta a cobrança, confere valor e referência, cashback uma vez) e o pedido vira **Pago**.
5. Recusado: o pedido segue "Aguardando pagamento", a tela do pedido mostra o motivo e o formulário para tentar de novo (`POST /pedido/{id}/cartao`) com o mesmo cartão ou outro.
6. Se a confirmação falhar depois da cobrança, o webhook ou a `SincronizacaoPagamentosJob` concluem o pedido.

Segurança: número, validade e CVV existem só durante a requisição. Não são gravados, não entram no modelo da tela e o `toString` de `DadosCartao` os omite. Nada novo no banco (não há `ALTER TABLE` para o cartão direto). O IP do comprador vem de `X-Forwarded-For` (só se tiver formato de IP) ou do `remoteAddr`.

Cartões de teste do Sandbox: ver https://docs.asaas.com/docs/cartoes-para-teste. Parcelamento não está implementado: o valor da parcela divergiria do total do pedido na conferência do webhook.

## Testes locais

O Asaas precisa alcançar um endpoint público HTTPS. Para testes locais, exponha temporariamente a porta da aplicação com um túnel HTTPS (por exemplo, Cloudflare Tunnel ou ngrok) e cadastre a URL pública. Sandbox e Produção têm credenciais e webhooks independentes.

## Observações

A API do Asaas exige que a conta tenha condições de receber Pix. A disponibilidade do Sandbox e os dados de clientes de teste devem ser conferidos no painel/documentação oficial. O projeto acadêmico não precisa de CNPJ para desenvolver e executar a lógica local; a habilitação de recebimentos reais depende dos requisitos cadastrais e de aprovação do provedor.

## Referências oficiais consultadas

- [Criar cobrança Pix](https://docs.asaas.com/docs/cobrancas-via-pix)
- [Consultar QR Code Pix](https://docs.asaas.com/reference/obter-qr-code-para-pagamentos-via-pix)
- [Receber eventos no Webhook](https://docs.asaas.com/docs/receba-eventos-do-asaas-no-seu-endpoint-de-webhook)
- [Eventos de cobrança](https://docs.asaas.com/docs/webhook-para-cobrancas)
- [FAQ do Sandbox](https://docs.asaas.com/docs/faq-sandbox-1)

O Sandbox pode ter restrições em alguns fluxos de QR Code Pix, conforme a FAQ oficial. Se o QR Code não puder ser pago no Sandbox, isso não significa necessariamente que o endpoint de produção terá o mesmo comportamento; valide as limitações antes da apresentação final.


## CPFs e dados ficticios
O perfil local `dev` limpa CPFs do H2 em cada inicializacao e fixa a URL Sandbox. O data.sql nao cria mais conta admin; o primeiro admin vem de ADMIN_INICIAL_EMAIL/ADMIN_INICIAL_SENHA e nao possui CPF. CPF ficticio/invalido nao deve ser enviado ao gateway; para transacoes de teste, utilize dados aceitos pelo Sandbox. O checkout continua validando CPF para o Pix.
