# Estabilidade e segurança — atualização Asaas

- CSRF vale para TODA requisição que altera dados (POST/PUT/PATCH/DELETE), inclusive `POST /perform_login` e `POST /logout`. As únicas exceções são `POST /webhooks/asaas` (autenticado pelo header `asaas-access-token`) e `/h2-console/**` (só existe no perfil `dev`, exige ADMIN).
  - Formulários Thymeleaf usam `th:action` e recebem o campo `_csrf` sozinhos; um formulário novo com `action="..."` puro NÃO recebe o token e será recusado.
  - Chamadas `fetch`/AJAX de escrita precisam mandar o token no cabeçalho (exemplo em `templates/admin/pedido/separacao.html`: meta `_csrf` e `_csrf_header`).
  - Sair da conta é um formulário POST no menu lateral (`fragments/fragmentos.html`); `GET /logout` não desloga mais.
  - Formulário enviado com token vencido (página aberta há muito tempo ou sessão expirada) vai para `/acesso-negado?motivo=csrf`; chamadas de dados recebem 403 em JSON.
  - Antes de 2026-12-01 a proteção cobria só `/admin/separacao/**`, `/admin/usuarios/**`, `/esqueci-senha` e `/redefinir-senha`, e o logout era GET; esta documentação dizia que o CSRF valia para tudo, o que não era verdade.
- O webhook consulta o estado atual da cobrança na API Asaas antes de atualizar o pedido.
- Webhook do Asaas (2026-12-01): o token do cabeçalho é conferido por `AsaasWebhookTokenFilter` antes de o corpo ser lido (401 sem ler o JSON; 413 para corpo declarado acima de 64 KB); o controlador confere de novo e só aceita id de cobrança no formato de identificador. Testes: `AsaasWebhookSegurancaTests`, `CsrfProtecaoTests`.
- Persistência (2026-12-01): `application.properties` deixou de ligar o console H2 e o log de SQL por padrão (só o perfil `dev` liga); `SQL-PRODUCAO.sql` passou a conter as colunas `asaas_invoice_url` e `asaas_bank_slip_url`. Banco de produção ainda sem schema-base versionado (Fase 2 do plano).
- A integração usa Sandbox por padrão e credenciais fornecidas por variáveis de ambiente.
- Não versione chaves API nem tokens do webhook.
- Para testar o webhook localmente, exponha a aplicação por HTTPS usando um túnel e cadastre a URL pública no painel Sandbox.
