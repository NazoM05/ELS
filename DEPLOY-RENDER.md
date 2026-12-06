# Deploy no Render (plano gratuito)

O Render não tem ambiente Java pronto, então o projeto sobe por Docker (`Dockerfile` na raiz). O arquivo `render.yaml` descreve o serviço.

## Antes de subir
1. Crie o repositório no GitHub como **privado**. O `data.sql` não traz mais conta de administrador nem senha de teste.
2. Envie com `git push` (não arraste arquivos pelo site). O `.gitignore` já deixa de fora `target/`, `dados/`, `uploads/` e `secrets-local.properties`.
3. Gere uma **API Key nova** no painel Sandbox do Asaas (a antiga já passou por arquivo de projeto e conversa) e um token de webhook novo, de 32+ caracteres.

## Criar o serviço
1. Render > New > **Blueprint** > escolha o repositório. O Render lê o `render.yaml` e pede `KEY_ASAAS`, `ASAAS_WEBHOOK_TOKEN`, `ADMIN_INICIAL_EMAIL` e `ADMIN_INICIAL_SENHA` (senha com 8 a 64 caracteres, letra e número).
   (Alternativa manual: New > Web Service > Docker > Free, e cadastre as variáveis do `render.yaml`.)
2. Aguarde o build (alguns minutos). A URL será `https://nazo-mo-ambique.onrender.com` (ou parecida).
3. No painel Sandbox do Asaas, cadastre o webhook `https://SUA-URL.onrender.com/webhooks/asaas` com o **mesmo token**, eventos `PAYMENT_CONFIRMED`, `PAYMENT_RECEIVED` e `PAYMENT_REFUNDED` (os dois primeiros confirmam o pedido; os demais só atualizam a situação da cobrança). No Render, `/webhooks/asaas` é público: o único controle de acesso é o token, por isso use um valor aleatório de 32+ caracteres e troque-o se vazar.

## Como funciona neste perfil (`render`)
- **Banco de dados**: com `DB_URL` definido, usa **PostgreSQL** e os dados (pedidos, cadastros, produtos editados, perfis) **ficam guardados** entre reinícios, deploys e hibernação. Sem `DB_URL`, cai no H2 em memória e tudo some a cada início (só para demonstração). Veja "Banco de dados persistente" abaixo.
- O `data.sql` funciona no H2 e no PostgreSQL e só **insere o que falta**: não sobrescreve produtos, estoque nem dados de clientes já salvos.
- Os arquivos de `uploads/` (imagens de produto, logo, configurações da loja) também são copiados para o banco (`ArquivosPersistentes`), porque o disco do Render é apagado a cada deploy.
- Imagens dos produtos devem ficar em `src/main/resources/static/img` (vão no repositório).
- Contas de teste `admin`, `separador` e `user` (senha `1234`) são recriadas a cada início pelo `UsuariosDevInitializer` (perfis `dev` e `render`), iguais ao localhost. **Qualquer pessoa com a URL pode entrar como admin**: use só em demonstração e, depois dela, troque a senha pelo painel ou remova a classe.
- Console H2 desligado.

## Antes de apresentar
- Abra o site uma vez para acordar o serviço (leva cerca de 1 minuto).
- Faça um pedido de teste, gere o Pix e confirme o pagamento no painel Sandbox.

## Banco de dados persistente

1. Crie um banco PostgreSQL (no Render: **New → Postgres**, mesma região do serviço; ou outro provedor, como Neon ou Supabase).
2. No serviço web, em **Environment**, adicione:
   - `DB_URL` = `jdbc:postgresql://HOST:5432/NOME_DO_BANCO` (no Render, use o *Internal Database URL* trocando `postgresql://usuario:senha@` por `jdbc:postgresql://`)
   - `DB_USERNAME` = usuário do banco
   - `DB_PASSWORD` = senha do banco
3. Salve; o Render faz um novo deploy. Na primeira subida as tabelas são criadas e o `data.sql` carrega os produtos.

Atenção: o Postgres **gratuito** do Render expira 30 dias depois de criado. Para não perder os dados, mude para um plano pago antes disso ou use um provedor com plano gratuito sem prazo.
