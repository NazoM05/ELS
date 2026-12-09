# Estilo London Store (ELS)

Loja virtual de moda urbana desenvolvida como projeto do curso **Técnico em Informática**.
Feita em **Java 25 + Spring Boot 4 + Thymeleaf**, com catálogo, carrinho, checkout com Pix, cartão e boleto,
frete calculado, área do cliente, painel administrativo e emissão de nota fiscal (real ou simulada para estudo).

**Site no ar:** <https://nazo-mo-ambique.onrender.com>
(plano gratuito do Render: o primeiro acesso depois de um tempo parado pode levar cerca de 1 minuto para acordar)

---

## Funcionalidades

### Para o cliente
- Vitrine com busca, filtros, ordenação, coleções (Vice City, Imortal Tricolor, Urban Culture) e Outlet com preço riscado.
- Página de produto com galeria, tamanhos, estoque por tamanho e guia de medidas.
- Favoritos, carrinho e checkout com vários endereços salvos.
- Pagamento por **Pix** (QR Code), **cartão de crédito** (inclusive cartões salvos de forma tokenizada) e **boleto**, via Asaas.
- Frete pelos Correios ou por várias transportadoras via **Melhor Envio**, com frete grátis configurável.
- Carteira com **cashback**, histórico de pedidos, rastreio e DANFE.
- **Troca, desistência e defeito** solicitados direto na tela do pedido, dentro dos prazos da política da loja.
- E-mails da loja: pedido recebido, pagamento confirmado (com DANFE simplificada), enviado, entregue e cancelado.

### Para a equipe
- Painel com faturamento, pedidos recentes e **estornos pendentes**.
- Gestão de produtos, estoque, campanhas, aparência do site (cores, textos, logo) e usuários (cliente, separador, administrador).
- Tela de **separação de pedidos** para o separador, com etiqueta de envio.
- **NF-e** pelo Focus NFe ou em modo **simulado** (nota fictícia, "SEM VALOR FISCAL", para apresentação do curso).
- Estorno automático no cancelamento, com novas tentativas e confirmação pelo Asaas.
- Auditoria do histórico de cada pedido.

### Segurança
- Spring Security com papéis, CSRF em todos os formulários, logout por POST.
- Bloqueio temporário de login após senhas erradas, limites de tentativa na recuperação de senha e no webhook.
- Cabeçalhos de segurança (CSP mínima, Referrer-Policy, Permissions-Policy) e cookie de sessão seguro.
- Nenhum segredo no código: tudo por variáveis de ambiente.

---

## Tecnologias

| Camada | Uso |
|---|---|
| Back-end | Java 25, Spring Boot 4 (Web MVC, Data JPA, Security, Mail), Lombok |
| Front-end | Thymeleaf, HTML, CSS único (`static/css/site.css`), JavaScript puro |
| Banco | H2 (desenvolvimento e testes), PostgreSQL (produção), Flyway (opcional) |
| Integrações | Asaas (pagamentos), Correios e Melhor Envio (frete), Focus NFe (nota fiscal), SMTP (e-mails), ViaCEP |
| Qualidade | JUnit 5, MockMvc, GitHub Actions (testes e subida com PostgreSQL a cada PR) |
| Hospedagem | Render (Docker) |

---

## Como rodar localmente

Requisito: **JDK 25**.

```bash
# Windows
run-dev.bat        # ou ./run-dev.ps1 no PowerShell

# Linux / macOS
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Acesse <http://localhost:8080>. O perfil `dev` usa um banco H2 local em `./dados/` e cria contas de teste.
Detalhes, contas de teste e integrações opcionais (Asaas sandbox, SMTP): [`DEV.md`](DEV.md).

Testes:

```bash
./mvnw test
```

---

## Configuração (variáveis de ambiente)

Copie [`secrets-local.properties.example`](secrets-local.properties.example) (local) ou use as variáveis do Render.
As principais:

| Variável | Para quê |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL (sem elas, usa H2 em memória) |
| `ADMIN_INICIAL_EMAIL`, `ADMIN_INICIAL_SENHA` | primeiro administrador |
| `ASAAS_ENABLED`, `KEY_ASAAS`, `ASAAS_WEBHOOK_TOKEN` | pagamentos |
| `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` | e-mails |
| `MELHOR_ENVIO_TOKEN`, `MELHOR_ENVIO_CONTATO` | frete por transportadoras |
| `FISCAL_ENABLED`, `FISCAL_AMBIENTE` (`simulado`, `homologacao`, `producao`) | nota fiscal |
| `FLYWAY_ENABLED` | migrações versionadas do banco |

Nunca coloque tokens ou senhas no código, no Git ou em prints.

---

## Documentação

- [`DEPLOY-RENDER.md`](DEPLOY-RENDER.md): publicação no Render.
- [`AGENTS.md`](AGENTS.md): regras do projeto (CSS único), plano de desenvolvimento e histórico de entregas.
- [`docs/`](docs): pagamentos ([Asaas](docs/ASAAS.md)), [nota fiscal](docs/NOTA-FISCAL.md), [banco de dados e backup](docs/BANCO-DE-DADOS.md),
  [Correios](docs/CORREIOS.md), [pedidos](docs/PEDIDOS.md), [cashback e carteira](docs/IMPLEMENTACAO-CASHBACK-CARTEIRA.md),
  [cartões salvos](docs/CARTOES-SALVOS.md), [recuperação de senha](docs/EMAIL-RECUPERACAO-SENHA.md) e outros.

---

## Créditos

Projeto desenvolvido pela equipe:

| Participante | GitHub |
|---|---|
| Thiago Müller de Freitas (responsável pelo projeto) | [@NazoM05](https://github.com/NazoM05) |
| Rodrigo | [@rodr1sk](https://github.com/rodr1sk) |
| Knando | [@knando](https://github.com/knando) |
| mocambiquedestroyer | [@mocambiquedestroyer](https://github.com/mocambiquedestroyer) |

Partes do código e da documentação foram escritas com apoio do assistente de IA Claude (Anthropic), sob revisão da equipe.

---

## Aviso

Projeto acadêmico. A nota fiscal em modo `simulado` **não tem valor fiscal** e nunca deve ser usada em vendas reais.
Pagamentos e frete devem ser testados nos ambientes sandbox antes de qualquer uso em produção.
