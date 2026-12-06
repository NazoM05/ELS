# E-mail de recuperação de senha

A aplicação envia o código de redefinição por SMTP usando `spring-boot-starter-mail` e `RedefinicaoSenhaService`.

## Variáveis de ambiente obrigatórias

Configure no ambiente onde a aplicação roda (Render/servidor/local):

- `SMTP_HOST`: servidor SMTP do provedor de e-mail.
- `SMTP_PORT`: normalmente `587` com STARTTLS.
- `SMTP_USERNAME`: usuário/autenticação SMTP.
- `SMTP_PASSWORD`: senha de app ou credencial SMTP (não é necessariamente a senha normal da caixa postal).
- `SMTP_FROM`: endereço remetente autorizado pelo provedor.

O envio é considerado configurado somente quando host, usuário, senha e remetente estão preenchidos. Sem eles, a solicitação falha com mensagem genérica na tela e não grava um código ativo.

## Fluxo e segurança

- Resposta da página não revela se o e-mail está cadastrado.
- Código numérico de seis dígitos, armazenado como hash.
- Validade de 15 minutos e uso único.
- Limites de tentativas (por conta, guardados no banco na linha do código):
  - 5 erros por código: ao chegar no quinto o código deixa de valer, mesmo que o certo seja digitado depois.
  - 10 erros por hora somados entre TODOS os códigos da conta: pedir um código novo troca o segredo, mas não devolve as tentativas já gastas. Passado o limite, nem o código certo é aceito até a janela (1 hora, contada a partir do primeiro erro) terminar.
  - 3 códigos enviados por hora e intervalo mínimo de 60 segundos entre eles. Pedidos acima do limite são ignorados em silêncio (a resposta da tela continua a mesma), assim não se descobre quais e-mails existem nem se enche a caixa de alguém.
  - As leituras e gravações desses contadores travam a linha do código (`PESSIMISTIC_WRITE`): várias requisições simultâneas não conseguem "ler 0 erros" ao mesmo tempo para furar o limite.
  - Conta desativada não redefine senha, nem com código emitido antes da desativação.
- Efeito colateral aceito: quem erra de propósito 10 vezes consegue bloquear a recuperação daquela conta por até 1 hora (o login normal não é afetado).
- Ainda NÃO existe limite por IP. Atrás do proxy do Render ele só funciona se o IP real for lido do cabeçalho `X-Forwarded-For` (`server.forward-headers-strategy`); sem isso todos os clientes pareceriam um só e um limite por IP bloquearia a loja inteira. Fica como decisão pendente.
- Banco de produção (`ddl-auto=validate`): rode o trecho "Recuperação de senha" de `SQL-PRODUCAO.sql` antes de subir esta versão (4 colunas novas).
- A senha nova exige 8 a 64 caracteres, pelo menos uma letra e um número.
- O SMTP real só pode ser validado com credenciais válidas e acesso de rede ao provedor. A inspeção do repositório não comprova entrega na caixa de entrada; faça um teste com uma conta controlada e confira também spam.

Nunca grave credenciais SMTP em `application*.properties`, Git ou ZIP. Use variáveis de ambiente ou `secrets-local.properties` fora do repositório.
