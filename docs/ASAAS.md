# Integração Asaas — Nazo Moçambique

A integração utiliza exclusivamente o Asaas para Pix dinâmico. O ambiente padrão é o Sandbox; nenhum pagamento real é processado enquanto `ASAAS_ENABLED=false` ou enquanto forem usadas as credenciais Sandbox.

## Variáveis de ambiente

Copie `.env.example` para seu ambiente de execução e configure:

- `ASAAS_ENABLED=true`
- `ASAAS_BASE_URL=https://api-sandbox.asaas.com/v3`
- `KEY_ASAAS`: chave API gerada no painel Sandbox.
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


## Cartão de crédito e boleto no checkout

O checkout cria a cobrança pela API `POST /payments` usando `billingType=CREDIT_CARD` ou `billingType=BOLETO`. Para cartão, a aplicação encaminha o cliente para `invoiceUrl`, página hospedada pelo Asaas; os dados do cartão não passam nem são armazenados no servidor da loja. Para boleto, a tela do pedido oferece `bankSlipUrl` para abrir/imprimir o PDF.

A confirmação financeira continua dependendo do webhook de pagamentos do Asaas (eventos `PAYMENT_CONFIRMED` / `PAYMENT_RECEIVED`) e da consulta server-to-server à cobrança. A URL de retorno não confirma pagamento. O job de sincronização também consulta pedidos pendentes com qualquer forma de pagamento Asaas.

Em produção, antes de publicar, executar `sql/asaas-cartao-boleto-postgresql.sql`, pois o perfil `prod` utiliza `spring.jpa.hibernate.ddl-auto=validate`. Em desenvolvimento, o Hibernate atualiza o schema automaticamente.

No Sandbox, use os cartões de teste e os cenários de boleto documentados pelo Asaas. A integração não coleta número, validade ou CVV do cartão no site; o preenchimento ocorre no ambiente hospedado do Asaas.
