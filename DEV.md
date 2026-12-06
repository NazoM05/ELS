# Ambiente de desenvolvimento local

## Requisitos
- JDK 25 (o projeto define Java 25 no `pom.xml`).
- Windows: execute `run-dev.bat` ou `run-dev.ps1` na raiz do projeto.

## Execução
1. Instale e configure o JDK 25. Confirme com `java -version`.
2. Abra a pasta `ELS`.
3. Execute `run-dev.bat` (Windows CMD) ou `./run-dev.ps1` (PowerShell).
4. Acesse http://localhost:8080.
5. Console H2: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./dados/nmb`, usuário `sa`, senha em branco).

O perfil `dev` usa banco H2 persistente local (`./dados/nmb`), SQL detalhado e console H2. Os dados de desenvolvimento ficam separados do banco PostgreSQL de produção.

## Asaas Sandbox (opcional)
Por padrão, Asaas fica desligado no perfil dev para evitar chamadas externas acidentais. Para testar Pix, copie `src/main/resources/secrets-local.properties.example` para `src/main/resources/secrets-local.properties`, configure `ASAAS_ENABLED=true` e `KEY_ASAAS` com chave **Sandbox**. O perfil dev aponta para `https://api-sandbox.asaas.com/v3`; não use chave de produção. Configure `ASAAS_WEBHOOK_TOKEN` quando for testar webhook.

## E-mail (opcional)
Para testar recuperação de senha por e-mail, preencha SMTP no arquivo local de segredos. Para Gmail, use senha de aplicativo, não a senha normal da conta.

## Administrador inicial (opcional)
Preencha `ADMIN_INICIAL_EMAIL` e `ADMIN_INICIAL_SENHA` no arquivo local de segredos, se a aplicação suportar a criação inicial configurada. Use senha de teste forte.

## Limpeza/reset do banco local
Pare a aplicação e faça backup ou remova o diretório `dados/` para recriar o H2 do zero. Isso apaga os dados locais. Nunca remova/alterar o banco de produção para resetar o ambiente dev.


### Contas de teste (perfil dev)

Ao iniciar com o perfil `dev`, o sistema cria automaticamente, caso ainda não existam, estas contas locais:

- Administrador: usuário `admin`, senha `1234` (perfil `ROLE_ADMIN`).
- Separador: usuário `separador`, senha `1234` (perfil `ROLE_SEPARADOR`).

As contas são criadas apenas no perfil `dev`; usuários já existentes com esses nomes não têm senha ou perfil sobrescritos. **Não use essas credenciais em produção.**
