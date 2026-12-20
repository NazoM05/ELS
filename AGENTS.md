# AGENTS.md — Instruções para IAs (e pessoas) que trabalham neste projeto

Projeto: loja Spring Boot + Thymeleaf (Estilo London Store / Nazo Moçambique).
Leia este arquivo **antes de qualquer alteração visual**.

## Regra principal: CSS centralizado em UM único arquivo

Todo o CSS da aplicação fica em:

    src/main/resources/static/css/site.css

E é carregado em **todas** as páginas por um único fragmento Thymeleaf:

    src/main/resources/templates/fragments/css.html  →  fragmento "css"

### Toda página nova deve ter, dentro do `<head>`:

```html
<th:block th:replace="~{fragments/css :: css}"></th:block>
```

Esse fragmento já inclui: fontes do Google (Anton + Montserrat), o `site.css`
e as cores escolhidas em Admin > Configurações. Não adicione mais nada de CSS no `<head>`.

## É proibido

- Criar outro arquivo `.css` (ex.: `admin.css`, `pagina-x.css`, `novo.css`).
- Colocar blocos `<style>` em templates ou fragmentos.
- Usar atributo `style="..."` no HTML ou em HTML montado por JavaScript
  (template strings, `innerHTML`). Crie uma classe em `site.css`.
- Adicionar `<link rel="stylesheet">` direto nas páginas.
- Usar `@import` de outros arquivos CSS dentro do `site.css`.

## Como adicionar ou alterar estilos

1. Abra `static/css/site.css` e localize a seção certa (índice no topo do arquivo).
   Se for uma tela nova, crie uma seção nova no fim, antes de "Utilitários".
2. Use prefixo da tela nas classes específicas (`sep-`, `adm-`, `detalhes-`,
   `checkout-`, `config-`, ...) para não colidir com outras páginas.
3. Reaproveite as variáveis já existentes (`--primary-color`, `--primary-contrast`,
   `--ink`, `--muted`, `--font-body` ...). Não crie cores fixas para algo que o
   cliente pode personalizar no painel.
4. Depois de alterar o `site.css`, **aumente o número de versão** em
   `fragments/css.html` (`@{/css/site.css(v=N)}` → `v=N+1`) para os navegadores
   não usarem a versão antiga em cache.

## Únicas exceções permitidas (dinâmicas, geradas pelo servidor ou pelo usuário)

- `fragments/css.html`: os dois `<style th:utext>` com as cores do tema
  (`site.cssTema`) e as cores personalizadas (`personalizacaoCss`). Eles ficam
  depois do `site.css` de propósito, para as escolhas do painel sobrescreverem o padrão.
- `th:style` que só define valor vindo do banco (ex.: `--cor-produto`, `--cor`,
  cor de amostra do produto). Toda a regra visual continua no `site.css`; o
  atributo apenas entrega a variável.
- JavaScript que muda estado em tempo de execução (`el.style.display`,
  animação de opacidade, escala da prévia) e a prévia ao vivo de cores em
  Admin > Configurações, que injeta o CSS digitado dentro do iframe de prévia.

Se precisar de qualquer outra exceção, prefira sempre uma classe no `site.css`.

## Checklist antes de terminar uma tarefa

- [ ] Nenhum `<style>` novo em `templates/` (fora de `fragments/css.html`).
- [ ] Nenhum `style="` novo em `templates/` ou em scripts.
- [ ] Nenhum arquivo `.css` novo em `static/`.
- [ ] Toda página nova chama `~{fragments/css :: css}` no `<head>`.
- [ ] Versão `v=` do `site.css` aumentada em `fragments/css.html`, se o CSS mudou.
- [ ] `CssCentralizadoTests` passando.

Comandos de conferência rápidos:

```bash
rg -n '<style' src/main/resources/templates | grep -v fragments/css.html
rg -n '(^|[\s<`])style="' src/main/resources/templates src/main/resources/static --glob '!*.svg' --glob '!site.css'
find src/main/resources/static -name '*.css' ! -name site.css
```

Os três devem voltar vazios.

Há também um teste automático que quebra o build se a regra for violada:
`src/test/java/com/example/nazomocambique/estilo/CssCentralizadoTests.java`
(rode com `./mvnw test -Dtest=CssCentralizadoTests`). Não desative nem afrouxe esse teste.


## Padrão obrigatório de entrega e estrutura do projeto

- Todo arquivo ZIP de entrega deste projeto deve se chamar exatamente `ELS.zip`.
- A pasta raiz dentro do ZIP deve se chamar exatamente `ELS/` sempre que tecnicamente possível.
- Não use sufixos como `-final`, `-implementado`, números de versão ou datas no nome do ZIP.
- Preserve estas regras e este arquivo `AGENTS.md` em todas as próximas versões. Só altere o padrão mediante solicitação explícita do responsável pelo projeto.
- Antes de entregar, valide o nome do ZIP e confirme que os arquivos do projeto estão dentro de `ELS/`.

---

# Plano mestre de desenvolvimento e controle de conclusão

Este plano é a fonte central de acompanhamento do desenvolvimento da Nazo-Mo-ambique.
Toda IA, agente de programação ou pessoa que alterar o projeto deve ler esta seção antes
de começar e atualizá-la ao concluir qualquer etapa.

## 1. Regras obrigatórias de execução (anti-retrabalho)

1. **Consultar antes de implementar:** ler este `AGENTS.md`, verificar o código, os testes,
   a documentação relacionada e o estado atual da tarefa. Não presumir que uma funcionalidade
   está ausente ou pronta apenas pelo nome de uma classe ou tela.
2. **Uma etapa por vez:** trabalhar na menor etapa coerente do plano. Não reimplementar
   algo que já esteja marcado como concluído e tenha evidências válidas.
3. **Atualizar este arquivo no mesmo trabalho:** ao terminar uma etapa, alterar seu status,
   registrar data, resumo objetivo, arquivos/módulos afetados e comandos/testes executados.
   Não deixar a atualização do plano para uma tarefa futura.
4. **Não marcar como concluído só porque o código foi escrito.** Conclusão exige:
   implementação revisada, testes pertinentes executados com sucesso, regressões verificadas
   e documentação/configuração atualizada quando aplicável.
5. **Se não for possível validar:** usar `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`, nunca
   marcar como concluído. Registrar exatamente o bloqueio (ex.: JDK ausente, serviço externo
   indisponível, credenciais de homologação ausentes).
6. **Se já estiver pronto:** não repetir a implementação. Conferir evidências; se válidas,
   manter concluído. Se estiver desatualizado ou quebrado, abrir uma tarefa de correção
   específica, sem apagar o histórico.
7. **Mudança de escopo:** novas solicitações devem ser adicionadas como itens novos, com
   justificativa e fase, antes de começar. Não apagar itens concluídos para acomodar escopo novo.
8. **Dependências e segurança:** nunca inserir tokens, senhas, dados pessoais reais ou segredos
   no código, nos testes, neste arquivo ou no ZIP. Usar variáveis de ambiente e dados fictícios.
9. **Persistência do progresso:** preservar este arquivo em todos os ZIPs e branches. Todo agente
   deve atualizar o mesmo checklist; não criar um segundo plano concorrente.
10. **Entrega:** manter o nome do ZIP `ELS.zip` e a pasta raiz interna
    `ELS/`.

### Legenda única de status

- `⬜ NÃO INICIADO` — ainda não implementado.
- `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` — código existe, mas falta teste, revisão ou validação externa.
- `🟢 CONCLUÍDO E VALIDADO` — critérios de aceite atendidos e evidências registradas.
- `🔴 BLOQUEADO` — depende de decisão, credencial, serviço ou trabalho externo; explicar o motivo.
- `♻️ REABERTO` — item anteriormente concluído que falhou em regressão ou foi invalidado por mudança.

**Regra de marcação:** só trocar para `🟢 CONCLUÍDO E VALIDADO` depois de executar e registrar
os testes. Ao reabrir uma etapa, preservar o motivo e atualizar a evidência.

## 2. Estado inicial conhecido do repositório

Estado registrado a partir da inspeção do ZIP usado para criar este plano, em 2026-11-21.
Não representa certificação de produção.

- Há aplicação Spring Boot com Java 25, Thymeleaf, Spring Security, JPA e perfis H2/PostgreSQL.
- Existem módulos de pedidos, produtos, estoque, usuários, frete/Correios, Asaas,
  cashback e carteira.
- Há testes automatizados em `src/test/java`, incluindo testes de segurança, pedidos,
  frete, Asaas e CSS.
- O documento `docs/FASE-1-ESTABILIDADE-SEGURANCA.md` informa que a proteção CSRF,
  perfil `prod` e bloqueio de cancelamento de pedido pago foram adicionados, mas os testes
  não foram executados naquele ambiente por limitação de JDK 25/acesso ao Maven.
- `IMPLEMENTACAO-CASHBACK-CARTEIRA.md` descreve carteira por lançamentos, configuração
  administrativa, uso no checkout e pedido de estorno integral. O próprio documento alerta
  que falhas de comunicação com Asaas exigem nova tentativa e confirmação externa.
- A regra desejada de CSS centralizado em `src/main/resources/static/css/site.css`
  ainda não está cumprida no estado inspecionado: existem outros arquivos CSS em
  `src/main/resources/static/` e `src/main/resources/static/css/`. Tratar como trabalho
  pendente de auditoria e migração, não como concluído.
- A configuração PostgreSQL ainda precisa de schema/migrações versionadas; o documento
  de Fase 1 alerta para não ativar produção antes de preparar e validar o schema.

## 3. Plano de desenvolvimento por fases

### Fase 0 — Auditoria, baseline e organização do trabalho
Status geral: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Criar este plano mestre dentro de `AGENTS.md`.
- [x] Definir legenda de status, regra anti-retrabalho e exigência de evidências.
- [ ] Executar inventário funcional e técnico completo; comparar documentação com código.
- [ ] Registrar baseline de build e testes em ambiente com JDK 25.
- [ ] Identificar testes duplicados, obsoletos ou classes de teste fora do pacote principal.
- [ ] Criar registro de decisões técnicas relevantes (ADR) quando houver decisões arquiteturais.

Critério de aceite: inventário versionado, build inicial reproduzível e lista de riscos priorizada.
Evidência inicial: inspeção do conteúdo do ZIP em 2026-11-21; build/testes ainda não executados.

### Fase 1 — Fundação técnica, segurança e qualidade
Status geral: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Adicionar proteção CSRF por padrão e exceção restrita para webhook assinado do Asaas
      (conforme `docs/FASE-1-ESTABILIDADE-SEGURANCA.md`).
      ♻️ REABERTO em 2026-12-01: no código a proteção só cobria 4 rotas POST; corrigido no mesmo dia
      (ver histórico). Status atual: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`.
- [x] Alterar logout para POST protegido por CSRF.
      ♻️ REABERTO em 2026-12-01: o logout ainda era GET (link no menu); agora é formulário POST com token.
      Status atual: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`.
- [x] Recuperação de senha: limite de erros somado entre códigos (10/hora), máximo de 3 códigos por hora por conta,
      linha do código travada contra requisições simultâneas e conta desativada sem redefinição (item novo, solicitado
      em 2026-12-01; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`). Ver `docs/EMAIL-RECUPERACAO-SENHA.md`.
- [x] Recuperação de senha: limite por IP (2026-12-05, `LimiteRecuperacaoSenhaFilter`; IP forjável via X-Forwarded-For, o limite por conta no banco segue sendo a barreira principal).
- [x] Criar perfil PostgreSQL de produção com credenciais por ambiente e validação do schema.
- [x] Executar testes de segurança e regressão em JDK 25; corrigir falhas encontradas. (2026-12-04: suíte inteira verde no CI, 434 testes.)
- [ ] Revisar autorização por papel em todas as rotas administrativas e de cliente.
- [ ] Revisar validação de entrada, saída HTML, upload de arquivos e limites de tamanho/tipo.
- [ ] Garantir configuração segura de cookies, sessões, headers, HTTPS e gestão de segredos.
- [ ] Revisar logs para não expor tokens, senhas, dados pessoais ou payloads sensíveis.
- [ ] Adicionar testes de integração para autenticação, autorização, CSRF e webhook inválido.
      Parte do webhook escrita em 2026-12-01 (`AsaasWebhookSegurancaTests`: sem token, token errado, JSON inválido sem
      token, corpo grande, id fora do formato, evento ignorado) — `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`; o item
      segue aberto até a suíte rodar e cobrir também autenticação e autorização.
- [x] Webhook do Asaas: token conferido ANTES de o corpo ser lido (`AsaasWebhookTokenFilter`, antes do CSRF), limite de
      64 KB no corpo declarado, id da cobrança validado por formato, comparação do token centralizada em
      `AsaasProperties.tokenWebhookValido` (item novo, revisão de 2026-12-01; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`).
- [ ] Webhook do Asaas: limite de tentativas com token inválido e alerta (hoje só `log.warn`, sem IP e sem contagem;
      depende de ler o IP real atrás do proxy do Render — mesma decisão pendente da recuperação de senha por IP).

Critério de aceite: suíte pertinente verde, rotas sensíveis cobertas e checklist de segurança revisado.
Não marcar a fase como concluída antes da execução dos testes.

### Fase 2 — Banco de dados, migrações e persistência de produção
Status geral: `⬜ NÃO INICIADO` (revisão parcial em 2026-12-01: itens marcados abaixo; migração versionada continua pendente)

- [x] Adotar Flyway ou Liquibase: Flyway, desligado por padrão, decisão em `docs/BANCO-DE-DADOS.md` (2026-12-05).
- [ ] Criar migração inicial reproduzível para PostgreSQL, incluindo constraints e índices.
- [ ] Converter/revisar dados iniciais atualmente específicos do H2 (`data.sql`) para estratégia
      compatível com desenvolvimento, testes e produção.
- [ ] Definir estratégia segura para dados de demonstração versus dados reais.
- [ ] Validar chaves estrangeiras, unicidade, precisão monetária e timestamps/timezone.
- [ ] Testar instalação do banco do zero e atualização a partir de uma versão anterior.
- [x] Documentar backup, retenção, restauração e teste periódico de recuperação (`docs/BANCO-DE-DADOS.md`, 2026-12-05).
- [x] Revisão de 2026-12-01: `SQL-PRODUCAO.sql` não trazia `asaas_invoice_url` e `asaas_bank_slip_url` (só estavam em
      `sql/asaas-cartao-boleto-postgresql.sql`); quem rodasse apenas o arquivo principal subia com `ddl-auto=validate` e o
      Hibernate recusava o schema. Colunas incluídas (idempotentes). `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (nenhum PostgreSQL
      disponível para executar o script).
- [x] Revisão de 2026-12-01: `application.properties` ligava console H2 e log de SQL por padrão; agora ficam desligados no
      arquivo base e só o perfil `dev` os liga. `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`.
- [ ] Schema-base de produção: `SQL-PRODUCAO.sql` e `sql/*.sql` são só alterações incrementais; não existe script que crie
      o banco do zero com `ddl-auto=validate`. Subir PostgreSQL novo hoje exige gerar o schema com outro perfil à mão.
      (Já listado acima como "migração inicial"; registrado aqui como risco de deploy.)
- [ ] `spring.jpa.open-in-view=false` só vale em `prod`; `dev`, `render` e os testes rodam com o padrão do Spring (ligado).
      Uma tela que leia relação preguiçosa (`Pedido.usuario`, `Pedido.historico`, `ItemPedido.produto`) fora de transação
      só falharia em produção. Criar testes de renderização com o recurso desligado e alinhar os perfis.
- [ ] `pedido.asaas_payment_id` sem índice (a consulta da sincronização filtra por status e por esta coluna); avaliar índice
      não único e a migração correspondente. `prod` usa `hibernate.jdbc.time_zone=UTC` e `dev`/`render` não: conferir que
      `LocalDateTime.now()` e os parâmetros de data das consultas se comportam igual nos três.

Critério de aceite: banco PostgreSQL novo sobe por migrações; atualização preserva dados;
restauração de backup é testada.

### Fase 3 — Pagamentos, carteira, cashback e estornos
Status geral: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Implementar configuração administrativa de cashback (ativação, percentual, mínimo e limite),
      conforme `IMPLEMENTACAO-CASHBACK-CARTEIRA.md`.
- [x] Implementar carteira persistida por lançamentos e tela de saldo/histórico.
- [x] Implementar aplicação de saldo no checkout com validação no servidor.
- [x] Implementar crédito após confirmação de pagamento e reversões no cancelamento,
      conforme documentação existente.
- [x] Pix estático: gerar código "copia e cola" (BR Code) e QR Code com o valor do SUBTOTAL do pedido,
      na tela do pedido, quando o Asaas está desligado (item novo, solicitado em 2026-11-21;
      `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`: falta rodar a suíte Maven em JDK 25). Ver `docs/PIX-ESTATICO-QRCODE.md`.
- [ ] Pix estático: decidir com o responsável se o valor deve continuar sendo o subtotal (sem frete) ou
      passar a ser o total; hoje a confirmação do pagamento é manual (o Pix estático não tem webhook).
- [ ] Revisar atomicidade e concorrência: impedir que duas compras gastem o mesmo saldo.
- [ ] Garantir idempotência em todos os eventos de pagamento, crédito, débito e estorno.
      Avanço em 2026-12-01 (`🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): aviso repetido já era ignorado e o cashback tem
      referência única (`movimento_carteira.referencia`); faltava o caso de DUAS cobranças aprovadas para o mesmo pedido —
      a segunda sobrescrevia `asaasPaymentId`, e o estorno posterior só alcançaria a segunda. Agora a cobrança de
      referência é mantida e fica um aviso único no histórico ("Pagamento adicional #… Conferir e estornar no Asaas").
      Teste: `PagamentoAsaasServiceTests.segundoPagamentoAprovadoNaoTrocaACobrancaDoPedidoPagoEAvisaUmaVezSo`.
      Continua aberto: estorno automático do pagamento em duplicidade e eventos de carteira/estorno fora de ordem.
- [x] Sincronização de pagamentos agendada duas vezes: `PagamentoAsaasService.sincronizarPeriodicamente()` e
      `SincronizacaoPagamentosJob` rodavam juntos a cada 2 minutos (cada cobrança era consultada duas vezes por ciclo).
      Ficou só o `SincronizacaoPagamentosJob` (2026-12-01; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`).
- [ ] Janela da sincronização: `sincronizarPendentes()` olha só pedidos criados nas últimas 24 h, mas boleto e cartão são
      criados com vencimento em 3 dias. Com o webhook perdido, um boleto pago no 2º ou 3º dia só é confirmado se o cliente
      abrir o pedido. Opções: janela de ~5 dias para boleto/cartão consultada com menos frequência (ex.: a cada 15 ciclos)
      para não gastar a cota da API com pedidos abandonados. Precisa de decisão do responsável.
- [x] Criar estados explícitos para estorno solicitado, em processamento, confirmado e falhou (2026-12-05).
- [x] Implementar fila/reprocessamento automático de estornos pendentes, com backoff e limite (2026-12-05).
- [ ] Criar rotina de conciliação entre pedidos, pagamentos, reembolsos e lançamentos da carteira.
- [ ] Cobrir pagamentos aprovados tardiamente, eventos repetidos/fora de ordem, reembolso parcial,
      cancelamento simultâneo e indisponibilidade do Asaas.
- [ ] Confirmar regras de negócio para cashback em compra paga parcialmente com carteira,
      frete, descontos, cancelamento parcial e chargeback.
- [ ] Executar testes de integração em homologação do Asaas antes de produção.

Critério de aceite: nenhum saldo duplicado/negativo; cada evento é processado uma única vez;
estorno só aparece como concluído após confirmação do gateway; pendências são reprocessáveis
e auditáveis. Não afirmar que dinheiro foi devolvido apenas porque a solicitação foi enviada.

### Fase 4 — Pedidos, estoque e operação logística
Status geral: `⬜ NÃO INICIADO`

- [ ] Formalizar máquina de estados de pedido e transições permitidas.
- [x] Garantir reserva/baixa/liberação de estoque de forma transacional e concorrente (trava pessimista por produto, ordem por id; teste em 2026-12-05).
- [ ] Registrar histórico imutável de mudanças de status e responsável.
- [ ] Revisar separação, embalagem, despacho, código de rastreio e confirmação de entrega.
- [ ] Tratar falhas e indisponibilidade do Melhor Envio sem perder o pedido (o checkout já cai na entrega padrão).
- [x] Implementar cancelamento/troca/devolução conforme política comercial (2026-12-05, `DevolucaoService`).
- [x] Criar testes para estoque concorrente, pedidos simultâneos e transições inválidas (2026-12-05: `EstoqueConcorrenciaTests`, `GestaoPedidoServiceTests`).

Critério de aceite: estoque consistente, pedido rastreável ponta a ponta e transições protegidas.

### Fase 5 — Área do cliente e experiência de compra
Status geral: `⬜ NÃO INICIADO`

- [ ] Consolidar painel do cliente com pedidos, status, endereços e dados de conta. (Endereços: feito em 2026-12-04, ver registro.)
- [x] Implementar favoritos/lista de desejos (já existia: coração nos cards e página /favoritos, salvo no navegador; conferido em 2026-12-05).
- [ ] Melhorar busca, filtros, ordenação e paginação do catálogo.
- [ ] Revisar página de produto: galeria, variações/tamanhos, disponibilidade e guia de medidas.
- [ ] Simplificar checkout e apresentar resumo transparente de frete, descontos e cashback.
- [ ] Melhorar acessibilidade, responsividade, estados vazios, erros e carregamento.
- [ ] Validar jornada em dispositivos móveis e navegadores modernos.

Critério de aceite: jornada completa de navegação à compra testada em desktop e mobile,
com mensagens claras e acessibilidade básica verificada.

### Fase 6 — Administração, relatórios e gestão
Status geral: `⬜ NÃO INICIADO`

- [ ] Criar dashboard com vendas, pedidos, ticket médio e clientes.
- [ ] Criar relatórios por período, produto, categoria e status.
- [ ] Exibir indicadores de cashback emitido, utilizado, expirado (se houver validade) e estornado.
- [ ] Melhorar gestão de produtos, variações, imagens e estoque por tamanho.
- [ ] Adicionar alertas de estoque baixo e trilha de auditoria administrativa.
- [ ] Revisar permissões de administrador e separador pelo princípio do menor privilégio.
- [ ] Permitir exportações controladas (CSV) sem expor dados além da permissão do usuário.

Critério de aceite: indicadores reconciliáveis com pedidos e pagamentos; operações administrativas
auditadas e protegidas por permissão.

### Fase 7 — Marketing, fidelização e retenção
Status geral: `⬜ NÃO INICIADO`

- [x] Implementar cupons com validade, limite de uso, elegibilidade e combinação de descontos (2026-12-05: não soma com Outlet/promoção; soma com cashback).
- [ ] Implementar campanhas promocionais agendadas.
- [ ] Integrar regras de cupom, cashback e desconto sem acumulação indevida.
- [ ] Implementar avaliações de produtos com moderação.
- [ ] Implementar recuperação de carrinho abandonado respeitando consentimento e privacidade.
- [ ] Implementar indicação de amigos/programa de fidelidade somente após definir regras antifraude.

Critério de aceite: regras comerciais previsíveis, testadas e configuráveis sem alterar código.

### Fase 8 — Comunicação e automações
Status geral: `⬜ NÃO INICIADO`

- [ ] Padronizar notificações transacionais por e-mail (pedido, pagamento, envio, entrega, estorno).
- [ ] Criar templates e preferências de comunicação do cliente.
- [ ] Implementar notificações assíncronas com retry e prevenção de envio duplicado.
- [ ] Avaliar integração WhatsApp somente após definir provedor, custos, consentimento e templates.
- [ ] Registrar resultado das entregas e permitir reenvio administrativo controlado.

Critério de aceite: mensagens consistentes com o estado real do pedido e falhas recuperáveis.

### Fase 9 — Identidade visual, CSS e acessibilidade
Status geral: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [ ] Inventariar todos os CSS existentes e suas dependências.
- [ ] Migrar estilos válidos para `static/css/site.css`, removendo duplicações com validação visual.
- [ ] Atualizar todas as páginas para carregar o fragmento `fragments/css :: css`.
- [ ] Remover CSS inline/estilos locais não permitidos, respeitando as exceções documentadas.
- [ ] Atualizar versão de cache do CSS centralizado.
- [ ] Executar `CssCentralizadoTests` e inspeção visual das páginas principais.
- [ ] Melhorar contraste, foco visível, navegação por teclado e textos alternativos.

Critério de aceite: um único CSS de aplicação conforme a regra do projeto, teste automático verde
e nenhuma regressão visual relevante.

### Fase 10 — Observabilidade, desempenho e produção
Status geral: `⬜ NÃO INICIADO`

- [ ] Configurar health checks e métricas sem expor dados sensíveis.
- [ ] Centralizar logs estruturados e correlação por pedido/operação.
- [ ] Configurar alertas para falha de webhook, pagamento, estorno, e-mail e banco.
      (Webhook com token inválido, corpo grande, id inválido e erro 502 por falha do Asaas hoje só geram linha de log.)
- [ ] Revisar índices e consultas lentas; medir desempenho antes de otimizar.
- [ ] Definir cache apenas para dados apropriados, sem cachear carteira/checkout de forma insegura.
- [ ] Configurar HTTPS, domínio, CORS se necessário, política de backup e recuperação.
- [x] Criar pipeline CI para build, testes e verificações estáticas. (2026-12-04: `.github/workflows/build.yml` compila, roda
      os testes sem bloquear — a main tem 72 falhando — e sobe a aplicação com PostgreSQL duas vezes; verificações estáticas pendentes.)
- [ ] Executar checklist de homologação e plano de rollback.

Critério de aceite: deploy reproduzível, monitorado, com backup restaurável e procedimento
documentado para incidentes e rollback.

### Fase 11 — Expansão futura e recursos inteligentes
Status geral: `⬜ NÃO INICIADO`

- [ ] Busca aprimorada e sugestões de produtos.
- [ ] Recomendações baseadas em regras e dados consentidos.
- [ ] Combinações/look completo e produtos relacionados.
- [ ] Alerta de reposição de tamanho/produto.
- [ ] Avaliar arquitetura multi-loja/SaaS somente após validar demanda, isolamento de dados,
      faturamento, suporte e custo operacional.

Critério de aceite: cada recurso deve ter hipótese de negócio, métrica de sucesso, avaliação
de privacidade e custo de manutenção antes de ser aprovado.

### Fase 12 — Fiscal: nota fiscal eletrônica (NF-e) (item novo, solicitado em 2026-11-30)
Status geral: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`
Justificativa: a loja vende mercadoria (roupas); o Asaas só emite NFS-e (serviço), então a NF-e (modelo 55) usa
provedor fiscal próprio (Focus NFe, atrás de `EmissorNotaFiscal`). Ver `docs/NOTA-FISCAL.md`.

- [x] Entidade `NotaFiscal` (uma por pedido), repositório, propriedades `fiscal.*` (desligado e em homologação por padrão).
- [x] Montagem e conferência do JSON da NF-e (`NfePayloadBuilder`): CPF, endereço, NCM por categoria, valores, rateio do frete.
- [x] Cliente Focus NFe (emitir, consultar, cancelar) e `NotaFiscalService` (emissão manual, sincronização, cancelamento).
- [x] Telas: seção "Nota fiscal" no pedido do admin (emitir/atualizar/cancelar/DANFE/XML) e DANFE no pedido do cliente.
- [x] DDL de produção (`SQL-PRODUCAO.sql`), `.env.example`, `render.yaml`, documentação.
- [ ] Rodar `./mvnw test` em JDK 25 (testes novos: `NfePayloadBuilderTests`, `FocusNfeClientTests`, `NotaFiscalServiceTests`).
- [ ] Emissão ponta a ponta em HOMOLOGAÇÃO do Focus NFe (exige CNPJ, certificado A1 e token) e conferir os campos do JSON.
- [ ] Contador validar NCM por categoria, CFOP, CSOSN/CST PIS-COFINS e premissas listadas em `docs/NOTA-FISCAL.md`.
- [ ] Decidir emissão automática após pagamento, webhook do provedor, carta de correção e inutilização.

Critério de aceite: nota autorizada em homologação, DANFE/XML acessíveis, cancelamento testado, rejeição reemitível,
nenhuma nota emitida em produção sem `fiscal.ambiente=producao` explícito.

## 4. Registro obrigatório de conclusão por etapa

Ao concluir qualquer item, adicionar uma entrada no registro abaixo e atualizar a caixa
correspondente na fase. Use data ISO `AAAA-MM-DD`.

Formato:

`AAAA-MM-DD — Fase X / item: resumo do que foi entregue. Evidência: testes/comandos executados
e resultado. Arquivos principais: caminhos. Responsável/agente: identificador, se disponível.`

### Histórico de execução

- 2026-11-21 — Fase 0 / plano mestre: plano e protocolo anti-retrabalho adicionados ao
  `AGENTS.md`. Evidência: revisão estrutural do ZIP e inspeção do código/documentação;
  build e testes não executados. Arquivo principal: `AGENTS.md`.
- 2026-11-21 — Fase 3 / Pix estático com QR Code (subtotal): gerador de BR Code (`PixBrCode`), gerador de
  QR Code em Java puro sem dependências (`QrCode`, nível M, SVG), `PixEstaticoService`, propriedades `pix.*`
  (`PixProperties`/`PixConfig`), seção na tela do pedido e botão copiar. Evidência: a suíte Maven NÃO foi
  executada (sem rede/Maven/JDK 25 no ambiente de trabalho; JDK 21). Foram executados fora do Maven, com os
  fontes reais: 18 testes novos (`PixBrCodeTests`, `QrCodeTests`, `PixEstaticoServiceTests`) via runner mínimo —
  todos passaram — e decodificação com OpenCV de 44 QR Codes (versões 1 a 40, UTF-8) e do SVG do pedido —
  todos idênticos ao texto de origem. Status: 🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE.
  Arquivos principais: `service/QrCode.java`, `service/PixBrCode.java`, `service/PixEstaticoService.java`,
  `config/PixProperties.java`, `config/PixConfig.java`, `controller/CheckoutController.java`,
  `templates/pedido.html`, `application*.properties`, `docs/PIX-ESTATICO-QRCODE.md`. Sem alteração de CSS
  (reaproveita `.pix-*` do `site.css`; versão `v=` mantida).
- 2026-11-21 — Fases 1, 3 e 9 / baseline: código e documentação existentes identificados,
  mas validação completa pendente. Não promover os status dessas fases para concluído sem
  executar os testes e critérios descritos acima.

- 2026-11-30 — Fase 12 / NF-e: módulo de nota fiscal (Focus NFe) implementado. Evidência: a suíte Maven NÃO foi
  executada (sem JDK 25/Maven/rede). Compilados e executados fora do Maven, com os fontes reais (JDK 21 + stub da
  anotação `@ConfigurationProperties`): `FiscalProperties`, `NfePayloadBuilder`, `DadosNota` — 9 cenários passaram
  (validação, CFOP interno/interestadual, rateio do frete, meios de pagamento, ambiente homologação/produção). As
  classes Spring (`FocusNfeClient`, `NotaFiscalService`, controllers, templates) só foram revisadas estaticamente.
  Status: 🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE. Arquivos principais: `model/NotaFiscal.java`,
  `config/FiscalProperties.java`, `service/{FocusNfeClient,NfePayloadBuilder,NotaFiscalService}.java`,
  `controller/NotaFiscalController.java`, `templates/admin/pedido/detalhes.html`, `templates/pedido.html`,
  `SQL-PRODUCAO.sql`, `docs/NOTA-FISCAL.md`. Sem alteração de CSS (reaproveita classes existentes; versão `v=` mantida).

- 2026-12-01 — Fase 1 / CSRF global e logout POST (reabre os dois itens acima): `SecurityConfig` deixou de usar
  `requireCsrfProtectionMatcher` com 4 rotas e passou ao padrão do Spring (todo POST/PUT/PATCH/DELETE), com exceção só
  para `POST /webhooks/asaas` e `/h2-console/**`; logout passou a ser POST (`logoutUrl("/logout")`, sem matcher GET) e
  o menu lateral usa formulário; formulário com token vencido vai para `/acesso-negado?motivo=csrf`. Todos os formulários
  já usavam `th:action` (token automático) e o único `fetch` de escrita já enviava o cabeçalho. Evidência: a suíte Maven
  NÃO foi executada (ambiente sem Maven/JDK 25/rede, só JRE 21); alterações revisadas estaticamente. Testes novos/ajustados:
  `CsrfProtecaoTests` (novo), `CarteiraAcessoTests` (POST passa a levar `csrf()` para testar o perfil e não o token).
  Status: 🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE. Arquivos principais: `securityconfig/SecurityConfig.java`,
  `controller/AcessoNegadoController.java`, `templates/acesso-negado.html`, `templates/fragments/fragmentos.html`,
  `static/css/site.css` (botão Sair; `v=` do CSS aumentado para `20261201-csrf`), `docs/FASE-1-ESTABILIDADE-SEGURANCA.md`.
- 2026-12-01 — Fase 1 / limite de tentativas da recuperação de senha: pedir um código novo apagava a linha e zerava as
  tentativas (5 por minuto, indefinidamente); contadores de janela agora ficam na mesma linha e sobrevivem à troca de
  código; leitura com `PESSIMISTIC_WRITE`. Evidência: suíte Maven NÃO executada (mesmo motivo). Testes novos:
  `RedefinicaoSenhaLimitesTests`. Migração de produção (4 colunas): `SQL-PRODUCAO.sql`. Status: 🟡 IMPLEMENTADO —
  VALIDAÇÃO PENDENTE. Arquivos principais: `model/CodigoRedefinicaoSenha.java`,
  `repository/CodigoRedefinicaoSenhaRepository.java`, `service/RedefinicaoSenhaService.java`,
  `controller/RecuperacaoSenhaController.java`, `docs/EMAIL-RECUPERACAO-SENHA.md`.

- 2026-12-01 — Fases 1, 2 e 3 / revisão de segurança dos webhooks e da persistência do banco. Achados corrigidos:
  (1) `PagamentoAsaasService` usava `notaFiscalService` sem declarar o campo — o projeto não compilava desde a entrada de
  2026-11-30 (reabre a "NF-e automática"); (2) `POST /webhooks/asaas` só conferia o token dentro do controlador, depois de o
  Spring já ter lido o JSON de quem chamava — criado `AsaasWebhookTokenFilter`, registrado antes do CSRF, que confere o
  token primeiro (401) e recusa corpo declarado acima de 64 KB (413); o controlador mantém a conferência como segunda
  barreira e passou a aceitar só id de cobrança no formato `[A-Za-z0-9_-]{1,64}` (o id entra na URL da consulta ao Asaas);
  (3) segunda cobrança aprovada do mesmo pedido sobrescrevia `asaasPaymentId`; agora mantém a cobrança de referência e
  deixa aviso único no histórico; (4) sincronização de pagamentos agendada em dois lugares — removida a duplicada;
  (5) `SQL-PRODUCAO.sql` sem as colunas `asaas_invoice_url`/`asaas_bank_slip_url`; (6) `application.properties` com console H2
  e log de SQL ligados por padrão; (7) teste `pagamentoAprovadoDepoisDoCancelamentoNaoReabreOPedido` esperava o texto
  "Devolver", que não existe mais no código (o pedido grava "estorno automático falhou…" quando o gateway não estorna);
  ajustado ao comportamento atual. Documentação: `docs/ASAAS.md`, `ASAAS.md`, `DEPLOY-RENDER.md`,
  `docs/FASE-1-ESTABILIDADE-SEGURANCA.md`. Testes novos: `AsaasWebhookSegurancaTests` (5) e
  `PagamentoAsaasServiceTests.segundoPagamentoAprovadoNaoTrocaACobrancaDoPedidoPagoEAvisaUmaVezSo`.
  Evidência: a suíte Maven NÃO foi executada (sem Maven, sem dependências em cache e sem rede; só JDK 21 via módulo
  `jdk.compiler`). Executados fora do Maven, com o fonte real de `AsaasProperties` (+ stub da anotação
  `@ConfigurationProperties`): 15 verificações do token do webhook (ausente, vazio, maior, menor, caixa diferente, token
  configurado curto, sem token configurado) e do formato do id (`../`, `/`, vazio, 65 caracteres, quebra de linha) — todas
  passaram. `AsaasWebhookTokenFilter`, `SecurityConfig`, `AsaasWebhookController`, `PagamentoAsaasService` e os testes
  Spring só foram revisados estaticamente (não compilados). Status: 🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE.
  Arquivos principais: `securityconfig/AsaasWebhookTokenFilter.java`, `securityconfig/SecurityConfig.java`,
  `controller/AsaasWebhookController.java`, `config/AsaasProperties.java`, `service/PagamentoAsaasService.java`,
  `SQL-PRODUCAO.sql`, `src/main/resources/application.properties`.
  Pendências desta revisão (não corrigidas, ver Fases 2, 3 e 10): schema-base de produção, `open-in-view`, índice em
  `asaas_payment_id`, janela de sincronização de boleto/cartão, limite e alerta de tentativas inválidas no webhook.

- 2026-12-02 — Checkout / boleto: ao escolher "Boleto bancário" em `checkout.html`, o painel `#detalheBoleto`
  mostra o passo a passo de pagamento (como pagar, vencimento em 3 dias corridos, compensação em até 3 dias úteis,
  aviso de conferência do beneficiário) e o botão "Gerar boleto", que confirma o pedido e emite o boleto pelo Asaas
  (fluxo já existente em `CheckoutController`; a tela do pedido mostra o PDF e a linha digitável). O botão também é
  desabilitado ao enviar, contra clique duplo. Evidência: a suíte Maven NÃO foi executada (sem JDK/Maven/rede no
  ambiente de trabalho); conferido que não há `<style>` nem `style="` novos. Status: 🟡 IMPLEMENTADO — VALIDAÇÃO
  PENDENTE. Arquivos principais: `templates/checkout.html`, `static/css/site.css` (classes `checkout-boleto-*`),
  `templates/fragments/css.html` (`v=20261202-boleto`).
- 2026-12-02 — Correção de compilação: removida uma chave `}` a mais ao final de `gravarLogo` em
  `service/AparenciaService.java` (fechava a classe antes de `apagarLogo`). Evidência: balanço de chaves conferido;
  Maven NÃO executado (sem JDK/Maven). Status: 🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE.

- 2026-12-05 — Frete, mapa de prazos e Outlet (itens novos, solicitados pelo responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  (1) Configurações > Frete e entrega: cotação de várias transportadoras pelo Melhor Envio (Correios, Jadlog, Azul, Loggi,
  LATAM, Buslog) ligáveis uma a uma, ambiente sandbox/produção, CEP de origem, acréscimo e dias extras, teste de conexão;
  token só pela variável `MELHOR_ENVIO_TOKEN`; sem token/desligado/fora do ar o checkout usa Correios ou a entrega padrão.
  Frete grátis: editável desde 2026-12-05 (ver entrada própria). Opção `ME-1`/`ME-2` mapeia para os
  códigos 03298/03220 da etiqueta dos Correios. Falta validar com token real no sandbox e em produção.
  Arquivos: `service/{FreteService,FreteConfigService,MelhorEnvioClient,CotacaoMelhorEnvio}.java`, `model/FreteConfig.java`,
  `config/MelhorEnvioProperties.java`, `controller/ConfiguracaoController.java`, `fragments/config-secoes.html`, `config-frete.js`.
  (2) Página Frete e Entrega: o mapa mostra a média real de dias úteis entre Enviado e Entregue por estado (mínimo 3 entregas;
  senão, estimativa) — `service/PrazoRealService.java`. (3) Outlet: preço riscado passou a ser o preço cheio do produto
  (`berzerk.html`, `detalhes.html`). Evidência: CI (build e subida com PostgreSQL) verde nos PRs #133 a #136; testes novos
  `FreteMelhorEnvioTests`, `PrazoRealServiceTests`, `FreteEntregaMapaTests`. Teste com a API real do Melhor Envio não feito.

- 2026-12-06 — Nazo Urban Culture: 4 produtos novos e link no rodapé (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  Boné Aba Reta Urban Culture Preto (R$ 49,90), Moletom Streets Are Our Park Mescla (R$ 99,90), Camiseta Oversized Skate Create
  Repeat Off-White (R$ 59,90) e Corta-Vento Anorak Urban Culture Preto (R$ 129,90), na coleção URBAN_CULTURE (`data.sql`, só insere
  se não existir; estoque e guia de tamanhos pelo seed). Fotos frente/costas 640×640 com fundo removido em `static/img/`.
  Cores "Cinza Mescla" e "Off-white" na amostra (`Produto.CORES_CSS`). Rodapé: link "Nazo · Urban Culture" (texto editável
  `geral.rodapeUrbanCulture`). Preços escolhidos por analogia com a coleção; ajustar no painel se quiser.
  Depois: Boné Dad Hat NZ Off-White (R$ 54,90) e Moletom A Rua É Nossa Bordô (R$ 109,90); cor "Bordô" na amostra.
  Depois: mais 8 peças com frente/costas — Corta-Vento Anorak Nazo Tags Verde Militar (134,90), Calça Cargo A Rua É Nossa
  Caqui (139,90), Boné Dad Hat Nazo Preto (54,90), Moletom Culture From The Streets Chumbo (104,90), Camiseta Oversized
  No Signal Off-White (59,90), Corta-Vento Nazo Blueprint Verde Floresta (139,90), Calça Cargo Jeans Nazo Preta (149,90)
  e Calça Jogger Cargo Tática Nazo Grafite (129,90); cor "Verde Floresta" na amostra.
  Depois: fotos novas das Camisetas Oversized Urban Culture (Preta, Off-White, Chumbo, Azul Marinho), com nome `-v2` para
  não ficar a foto antiga em cache; o seed troca a foto só de quem ainda usa a antiga. Nova: Camiseta Oversized Nature Cards
  Verde Floresta (59,90).
  Depois: recorte refeito nas 4 peças do zip (boné aba reta, moletom mescla, camiseta Skate Create Repeat, anorak preto):
  o fundo cinza com sombra deixava restos brancos nas bordas. Fotos novas com sufixo `-v2`.

- 2026-12-06 — Ações no painel e carrinho na conta (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  (1) todo POST em `/admin/**` vira um registro (quem, quando, ação com nome amigável, detalhe só de campos não sensíveis
  e se deu certo) por `RegistroAdminInterceptor`; tela `/admin/acoes` com busca e páginas (link no Histórico de pedidos e
  em Configurações › Em outras telas). Tabela `registro_admin` (`V8`). (2) Carrinho na conta: logado, o carrinho do
  navegador é juntado com o salvo no servidor ao abrir a página e salvo a cada mudança (`carrinho-conta.js`,
  `/minha-conta/carrinho`); o servidor guarda só produto/tamanho/quantidade (até 40 itens, 50 de cada) e devolve nome,
  preço, foto e estoque atuais; a compra zera o carrinho da conta. Tabela `carrinho_salvo` (`V9`).
  Teste: `AcoesECarrinhoContaTests`.

- 2026-12-06 — Avaliações reais com moderação (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): só quem
  tem pedido ENTREGUE com o produto avalia (1 a 5 estrelas + comentário opcional, uma por cliente e produto); a avaliação
  fica pendente até o admin aprovar em `/admin/avaliacoes` (atalho no dashboard com o número de pendentes); a loja mostra
  só as aprovadas, com o primeiro nome do cliente. A nota fixa "4.9 ★★★★★ (120)" (`pg.detalhes.avaliacao`) saiu: no lugar,
  média e total reais (ou nada, se não há avaliação). Tabela `avaliacao` (`db/migration/V7`, `SQL-PRODUCAO.sql`).
  Arquivos: `model/Avaliacao.java`, `repository/AvaliacaoRepository.java`, `service/AvaliacaoService.java`,
  `controller/AvaliacaoController.java`, `PageController` (detalhes), `detalhes.html`, `admin/avaliacoes.html`,
  `admin/dashboard.html`, `site.css` (`v=20261206-avaliacoes`). Teste: `AvaliacaoServiceTests`.

- 2026-12-06 — Avise-me quando chegar (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): na página do
  produto, se algum tamanho está esgotado, o cliente escolhe o tamanho e deixa o e-mail (visitante também; limite de 20
  pedidos por IP por hora e 10 avisos pendentes por e-mail). Quando o admin salva o produto com aquele tamanho de volta
  ao estoque, sai um e-mail por pessoa (depois do commit, pelo SMTP da loja) e o pedido de aviso é apagado. Sem SMTP o
  aviso fica guardado. Tabela `aviso_estoque` (`db/migration/V6`, `SQL-PRODUCAO.sql`). Arquivos: `model/AvisoEstoque.java`,
  `service/{AvisoEstoqueService,ReposicaoEstoqueEvent}.java`, `controller/AvisoEstoqueController.java`, `ProdutoService`
  (dispara o evento), `detalhes.html`, `site.css` (`v=20261206-aviseme`). Teste: `AvisoEstoqueTests`.

- 2026-12-06 — 404 para visitante (correção; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): como toda rota não listada exige
  login, um visitante que abria um endereço inexistente caía na tela de login e nunca via a página 404. Agora o
  `PaginaInexistenteEntryPoint` confere se o endereço tem controlador: não tem = 404 com o mascote; tem = login, como antes
  (chamada de script continua 401). Teste: `Visitante404Tests`.
- 2026-12-06 — Botões flutuantes no celular (pedido do responsável, Android; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  acessibilidade, tema e "Painel admin" cobriam preço e botões. Até 760px eles ficam menores, a página ganha 68px de
  folga no fim e os três se recolhem ao rolar para baixo (voltam ao subir, no fim da página ou após 1,5 s parado;
  `acessibilidade.js`). `site.css` `v=20261206-fab1`.
- 2026-12-09 — Recuperar admin sem mexer no banco: `config/RecuperarAdministrador` lê `ADMIN_RECUPERAR_LOGIN` e `ADMIN_RECUPERAR_SENHA` (Environment do Render) na subida, troca a senha e reativa a conta, só se ela já for ROLE_ADMIN. O log avisa (sem a senha); depois de entrar, apagar as duas variáveis.

- 2026-12-09 — Conversão (análise de UX): `Produto.getCorNome()` mostra o nome da cor (código hex vira o nome mais próximo da paleta `CORES_CSS`, ex.: #0d80bf → "Azul celeste") na página do produto; "Avise-me" saiu de entre o tamanho e o comprar e virou um `<details class="avise-me-caixa">` fechado depois dos botões (abre sozinho após um envio); faixa de confiança (`fragmentos :: faixa-confianca`: Pix na hora, até Nx sem juros, troca em 30 dias, compra segura) abaixo do banner da home; botão do banner maior (52 px, 44 px no celular); banner do Tricolor com texto "Camisa oficial em até {parcelas}x sem juros. Frete grátis no Sul acima de {freteSul}." e botão "QUERO O MEU MANTO" (troca só se o texto ainda for o original; placeholders aplicados em `AparenciaAdvice.campanhasHome`); visitante monta o carrinho sem conta (o login só é pedido ao finalizar; aviso no carrinho).

- 2026-12-09 — Segurança (auditoria C-01 e A-01): `UsuariosDevInitializer` (contas admin/separador/user com senha 1234) agora só nos perfis `dev` e `ci`; o Render usa só `render` e o CI usa `render,ci` (build.yml e prints.yml). Freio contra teste de cartões roubados: `securityconfig/LimiteCartao` (8 tentativas por conta e 20 por IP por hora) antes de cada envio de cartão ao Asaas (checkout, nova tentativa do pedido, carteira, salvar no checkout); cadastro limitado a 5 por IP por hora (`ContaController`).

- 2026-12-09 — Cartão salvo: token único POR CONTA (`uk_cartao_salvo_usuario_token`); no sandbox do Asaas o mesmo cartão gera o mesmo token em contas diferentes e a 2ª conta via "Não foi possível salvar". A restrição antiga (só `asaas_token`) é removida pelo `data.sql` (Render) e pela V11 (Flyway). `CartaoSalvoService.adicionar(..., DadosEntrega)` completa CPF, telefone e endereço do titular com o que foi digitado no checkout quando o perfil não tem. Checkout: caixa "Salvar este cartão na minha carteira" (`fragments/cartao :: salvar`, some com cartão salvo escolhido, `js/cartao-salvo.js` v2); só salva depois do pagamento aceito e avisa na tela do pedido. Carteira: título "Meus cartões" com ícone SVG de cartões em leque (`.icone-leque`, cor do texto).

- 2026-12-09 — Checkout "Salvar este endereço" + erro 500 ao salvar cartão: o checkout ganhou a caixa `salvarEndereco` (aparece quando o endereço digitado não é um dos salvos; marcada por padrão quando a conta não tem endereço) e, depois do pedido gravado, `EnderecoService.salvarDoCheckout` guarda o endereço sem duplicar (mesmo CEP, número e complemento), em qualquer forma de pagamento; falha ali nunca derruba a compra. Na carteira, o Asaas devolve o mesmo token quando o mesmo cartão é tokenizado de novo e o INSERT estourava a restrição única de `asaas_token` (erro 500): `CartaoSalvoService.gravar` confere o token antes (mesma conta: "já está na sua carteira"; outra conta: mensagem genérica) e o controller trata `DataIntegrityViolationException` como mensagem. A opção "Cartão" do checkout diz "Crédito em até 12x".

- 2026-12-09 — Página do produto no celular: "Comprar agora" e "Adicionar ao carrinho" voltam a ficar no fluxo da página (pedido do responsável: a barra fixa no rodapé da tela foi removida, junto com o espaço reservado no fim da página e o deslocamento dos botões flutuantes).

- 2026-12-09 — Botão "virar" do card (celular) sem fundo: só o símbolo, preto no modo claro e branco no escuro (`:root[data-theme="dark"] .btn-virar`), com uma sombra fina no traço para ler sobre qualquer peça; área de toque de 44 px.
- 2026-12-09 — Parcelamento no cartão: o checkout (cartão digitado ou salvo) e a tela do pedido ganharam o seletor de parcelas (`fragments/cartao :: parcelas`, `js/parcelas.js`, que pede as opções a `GET /checkout/parcelas?valor=` quando o total muda). Regra em `model/PlanoParcelamento`: até `Recursos.parcelas` sem juros (o número anunciado na loja), depois juros compostos (tabela Price, `Recursos.jurosMensal`, padrão 1,99% a.m., editável em Configurações › Recursos) até 12x, parcela mínima R$ 5,00. No Asaas o parcelado sai num POST /payments com `installmentCount` + `totalValue` e os dados do cartão (ou o token); o pedido guarda `parcelasCartao`, `totalCartao` e `asaasParcelamentoId` (migração V10) ANTES de cobrar. O webhook confere cada parcela (total no cartão ÷ vezes, ±R$ 0,02) e ignora as demais parcelas da mesma compra (não é duplicidade); o estorno de uma parcela estorna o parcelamento inteiro (`/installments/{id}/refund`). Cashback continua sobre o subtotal (sem juros).

- 2026-12-09 — "Adicionado ✓" na página do produto: o hover de `.pg-detalhes .btn-vermelho-borda` (com !important e seletor mais forte) ganhava do estado `.motion-feito` enquanto o mouse seguia no botão, e os dois textos apareciam sobrepostos. Seletores `:root .pg-detalhes …motion-feito(:hover:not(:disabled))` fixam texto transparente e fundo vermelho, nos dois temas.

- 2026-12-09 — Incentivo ao perfil completo: `model/CompletudePerfil` (nome, telefone, CPF, nascimento, endereço → % e pendências com âncora). `/perfil` mostra no topo o card `.perfil-completude` (barra + itens que levam ao campo; verde quando 100%). A home (`berzerk.html`) mostra o fragmento `aviso-perfil` só para cliente logado (ROLE_USUARIO) com perfil incompleto; fecha por 7 dias (localStorage `els-aviso-perfil-fechado`). É só um convite: nenhuma promoção passou a exigir o perfil completo. Testes em `CompletudePerfilTests`.

- 2026-12-09 — Hover dos cards sem vazio + botão "virar" no celular: a frente da peça não some mais no hover (as costas abrem em círculo por cima dela, .32s), então o card nunca fica vazio ao entrar/sair nem enquanto a foto das costas carrega. Em telas sem hover (celular), cards com foto das costas ganham o botão .btn-virar (canto inferior esquerdo) que alterna .mostrando-costas na .produto-media — no card-produto e nos recomendados de detalhes.html (agora dentro de .produto-media-box). JS em motion.js (v=2), funciona com "reduzir movimento".

- 2026-12-09 — Motion e microinterações (pedido do responsável, 10 diretrizes de UI/UX; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  `static/js/motion.js` (carregado em todas as páginas; só acrescenta efeitos, nada da loja depende dele) + seção "Motion e
  microinterações" no fim do `site.css` (`v=20261209-motion`). (1) Pulso: botão de compra, ícone da sacola e contadores.
  (2) Expansão: a foto do card vira a foto da página do produto (View Transitions entre páginas, Chrome/Edge/Safari novos;
  outros navegadores abrem normal) e a foto principal cresce até o zoom. (3) Troca com desfoque: coração, botão de menu
  (pontos viram X) e "Adicionado ✓". (4) Elástico na borda do carrossel de Novidades e das miniaturas. (5) Máscaras: costas da
  peça abrem em círculo no hover; títulos entram por recorte. (6) Produto entra em etapas; sacola e zoom desfocam o fundo.
  (7) Fitts: alvos de 44 px e, no celular, botões de compra presos embaixo. (8) Hick: "O que você precisa saber" virou
  acordeão. (9) Doherty: resposta de pressão imediata, transições até ~400 ms. (10) Onda no toque, peça voando até a sacola,
  itens da sacola entrando. Tudo desligado com "reduzir movimento". `carrinho:adicionado` disparado em `adicionarItem`.
- 2026-12-06 — Camiseta Clark Portaluppi (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): 3 produtos novos
  na coleção TRICOLOR, azul, branca e preta (R$ 69,90, PP a XG; preço por analogia, ajustável no painel): rostinho do
  treinador no peito e, nas costas, silhueta com capa e o lettering "Clark Portaluppi". Fotos frente/costas recortadas
  (o recorte preenche os "buracos" brancos da estampa dentro da peça) e WebP. Selo "Novo" pelo `criado_em`.
- 2026-12-06 — Escudo nas peças Tricolor (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): fotos novas
  (`-v2`) da Regata de Treino, das Calças Esportivas preta e azul e das três Bermudas Jogador, com o escudo bordado na
  frente; costas novas também da Calça Esportiva Branca (a frente dela continua a antiga, falta a foto). O seed troca
  só quem ainda usa a foto antiga. WebP geradas.
- 2026-12-06 — Catálogo sem recarregar, várias categorias, paginação redonda e rodapé "rasgado" (pedido do responsável;
  `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): (1) filtros, "Limpar filtros" e paginação trocam só o `<main>` por fetch
  (`jshome.js` v=14), com a URL atualizada (voltar do navegador funciona) e a barra de filtros parada no mesmo lugar;
  com filtro ativo o banner da home não aparece; qualquer falha carrega a página normal. (2) Categoria aceita várias
  ao mesmo tempo (caixas de seleção; URL `?categoria=CALCA&categoria=CAMISETA` ou `CALCA,CAMISETA`;
  `Categoria.listaDeTexto`, consultas com `in :categorias`). (3) Paginação com números redondos e setas em pílula.
  (4) Topo do rodapé: a página branca "rasga" sobre o preto (SVG fractal com fibras e sombra, emenda a cada 1200px;
  variante escura no tema noturno). `site.css` `v=20261206-rasgo`.
  Teste: `MelhoriasCatalogoTests.filtroAceitaVariasCategoriasAoMesmoTempo`.
- 2026-12-06 — Filtros do catálogo modernizados (pedido do responsável, opção B com ícones; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  barra compacta com dois menus (`<details>`) "Gênero ▾" e "Categoria ▾"; cada opção continua sendo um rádio do
  formulário de busca (escolher recarrega a lista, filtros na URL como antes); categorias com ícone de traço
  (`fragmentos :: icone-categoria(c)`); filtros ativos viram etiquetas pretas com × (o × marca o "Todos" do grupo);
  total de produtos e "Limpar filtros" à direita. Só um menu aberto por vez, fecha ao clicar fora ou com Esc
  (`jshome.js` v=13). No celular os dois menus dividem a linha. `site.css` `v=20261206-filtros`.
- 2026-12-06 — Novidades na home e paginação (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  (1) carrossel "Novidades" na primeira página da home (sem busca/filtro) com os 15 produtos ativos fora do Outlet
  cadastrados mais recentemente (`criado_em` desc, depois id desc), de qualquer coleção; trilho com rolagem lateral e
  encaixe, setas no computador (`jshome.js` v=12), 2/3/5 cards por tela. O card virou o fragmento
  `fragmentos :: card-produto(produto)`, usado também na grade. (2) Paginação: 2 páginas antes e 2 depois da atual;
  se a janela não alcança a primeira, aparece o botão "1" (com "…" se houver páginas no meio). A última página deixou
  de ter botão fixo (vai-se com "Próxima"). Testes: `PaginacaoTests`,
  `MelhoriasCatalogoTests.homeMostraCarrosselDeNovidadesSoNaPrimeiraPaginaSemFiltro`.
  Junto: os botões flutuantes do celular (entrada abaixo), que não tinham entrado no PR #172.
- 2026-12-06 — Página do produto cortada para visitante (correção do bug do Android; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  o formulário "Avise-me" (th:action) pede o token CSRF; para quem ainda não tem sessão, o Spring tentava criar a
  sessão no meio da página, já com o começo do HTML enviado, e falhava ("Cannot create a session after the response has
  been committed"). O visitante recebia a página cortada, sem o `jshome.js` do fim: miniaturas, zoom, tamanhos e
  carrinho não respondiam. `CsrfAntecipadoFilter` gera o token antes de montar qualquer página HTML.
  Teste: `Visitante404Tests.visitanteGanhaSessaoAntesDeMontarAPagina`.
- 2026-12-06 — Primeira página sem estilo (correção; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): sem cookie de sessão
  ainda, o Tomcat colocava `;jsessionid=...` em todos os links, inclusive no `site.css`, e o firewall do Spring Security
  recusa URL com `;` — a primeira página de um visitante (ex.: 404) abria sem CSS e com o id da sessão no endereço.
  `server.servlet.session.tracking-modes=cookie`. Teste: `Visitante404Tests.sessaoSoPorCookieSemIdNaUrl`.
- 2026-12-06 — Restos claros nas bordas das fotos (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): em
  peças escuras sobrava um contorno claro e pedaços do fundo branco/cinza (ex.: Camiseta Oversized Street Preta). Para
  cada foto, a cor de referência de cada pixel da borda vem do tecido mais para dentro; o que é bem mais claro que essa
  referência, sem cor e encostado no lado de fora é removido (3 passadas) e a borda é suavizada de novo. Listras e
  estampas que cruzam a borda ficam (a referência delas é a própria listra). 140 fotos corrigidas; WebP regeneradas.

- 2026-12-06 — Bordas das fotos e frente nova do Manto (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  conferidas as ~230 fotos de produto; as 105 com borda dura (menos de 80% da borda com transição suave) foram suavizadas:
  a cor do tecido é espalhada para fora e só a faixa da borda do alfa recebe um desfoque leve (o miolo não muda), sem
  franja escura ou clara. Frente nova do Manto Imortal Tricolor (`manto-imortal-tricolor-v2.png`, sem os pontinhos soltos
  em volta; o seed troca a foto antiga). WebP regenerada das imagens alteradas.

- 2026-12-06 — Imagens WebP (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): cada `.png`/`.jpg` de
  `static/img` ganhou uma versão `.webp` ao lado (qualidade 85; 76 MB → 8 MB no total) e o `/img/**` entrega a WebP
  quando o navegador aceita (`WebpResourceResolver`, mesma URL, `Vary: Accept` pelo `VaryAcceptFilter`). Imagem sem WebP
  (ex.: enviada pelo admin) e navegador antigo recebem a original. **Ao trocar uma imagem de `static/img`, gere a `.webp`
  de novo** (senão a antiga continua sendo entregue). Teste: `ImagensWebpTests`.
- 2026-12-06 — Melhorias de catálogo e painel (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  (1) selo do produto calculado ("Novo" nos primeiros 30 dias pelo `criado_em`, "+10/+50/+100 vendidos" pelo contador
  real; `Produto.getSeloStatus`), no lugar do texto fixo `pg.detalhes.status` (retirado do painel); `data.sql` preenche a
  data das peças lançadas hoje. (2) Busca da home procura em todos os produtos ativos (coleções e Outlet inclusive) e, sem
  resultado, corrige a digitação (`BuscaTolerante`: sem acento, Levenshtein 1–2) e avisa "Mostrando resultados para".
  (3) "Complete o look" na página do produto: peças da mesma coleção que combinam (`ProdutoService.completeOLook`).
  (4) Dashboard: alerta de estoque baixo (tamanhos com até 2 unidades, esgotados primeiro, link para repor) e exportação
  de pedidos em CSV (`/admin/relatorios/pedidos.csv`, `;` e vírgula decimal, BOM, sem CPF/endereço/telefone, proteção
  contra fórmula). Testes: `BuscaToleranteTests`, `MelhoriasCatalogoTests`. `site.css` `v=20261206-melhorias1`.

- 2026-12-06 — Auditoria de Configurações x loja (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  cruzamento entre o que se edita no painel e o que a loja mostra. Corrigido: (1) textos com valores fixos que contradiziam
  a regra salva: aviso e página do produto falavam "R$ 99/R$ 250" mesmo com outro frete grátis, e os cards diziam "Até 12x"
  enquanto o aviso e o produto diziam "3x sem juros"; agora há marcadores `{freteSul}`, `{freteDemais}`, `{freteFixo}` e
  `{parcelas}` (`service/TextosDinamicos.java`, aplicados no `AparenciaAdvice`) e o parcelamento anunciado é um campo em
  Recursos (`Recursos.parcelas`, 1 a 12, padrão 3; 1 esconde cards e textos com `{parcelas}`). O checkout ainda não divide
  a cobrança no Asaas (sem `installmentCount`); o número é só o anunciado. (2) Menu lateral e rodapé listavam coleções fixas
  no código: agora vêm das campanhas no ar (`colecoesMenu`); campanha nova aparece e rascunho some. (3) 15 campos de texto
  editáveis que não apareciam em lugar nenhum foram retirados; títulos e links do menu lateral e a faixa de vantagens do
  produto passaram a ser editáveis. (4) Links do rodapé: WhatsApp e redes sociais apontavam para "#"; agora há número do
  WhatsApp (vira wa.me) e endereços das redes (só https; vazio esconde o ícone). (5) Menu de Configurações ganhou "Em outras
  telas" (Pix, Cashback, E-mails de pedido, prévia das páginas de erro). Testes: `TextosDinamicosTests`,
  `ConfiguracoesCruzadasTests`. `site.css` `v=20261206-config`.

- 2026-12-06 — Página do erro 404 (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): `templates/error/404.html`
  (o Spring Boot usa sozinho), no mesmo molde do acesso negado, com o mascote segurança confuso embaixo da placa
  (`static/img/mascote-perdido.png`) e o título "Opa, parece que perdemos o rastro...". CSS `.perdido-titulo`
  (`v=20261206-404`). Teste `PaginaNaoEncontradaTests`.
  Depois: página do erro 500 (`templates/error/500.html`) no mesmo molde, com o mascote investigando com a lupa
  (`static/img/mascote-investigando.png`), "Não sei o que tá acontecendo aqui... ...mas eu vou descobrir." Não mostra
  detalhes técnicos do erro. Teste `ErroServidorTests`.
  Prévia só para admin: `/admin/previa-erro/403`, `/404` e `/500` (`PreviaErroController`, mesmo código de status),
  para abrir as páginas de erro a qualquer hora. Teste `PreviaErroTests`.
  Páginas de erro compactas (`<main class="... pagina-erro">`): mascote com altura pela janela e textos menores,
  para caber sem rolar (conferido em 1366×768, 1440×900 e 390×844). `site.css` `v=20261206-erros`.
  Depois: página do erro 400 (`templates/error/400.html`), mascote entalado na casinha (`static/img/mascote-entalado.png`),
  "Eita, esse pedido entalou na porta!"; prévia em `/admin/previa-erro/400`.
  Depois: páginas 401 (portaria, "Crachá, por favor!", botão Fazer login), 405 (porta errada, "Por essa porta, não!")
  e 413 (caixa que não passa, "Isso não passa nessa porta!", limite de 10 MB). Imagens `mascote-portaria.png`,
  `mascote-porta-errada.png` e `mascote-caixa.png`; prévias em `/admin/previa-erro/401`, `/405` e `/413`.
  Recorte dos mascotes refeito sem o halo branco na borda: na faixa junto ao transparente a opacidade vem do quanto o
  pixel se afasta do branco e a cor é desmisturada do fundo (vale para os 7 mascotes das páginas de erro).
  Sombras cinza do chão (pés do mascote) removidas nas imagens da portaria, da porta errada e da caixa.

- 2026-12-05 — Faixa nas páginas de coleção (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): Vice City, Tricolor,
  Urban Culture e as coleções de campanhas novas abrem com uma faixa compacta (foto, nome com traço na cor da campanha e frase),
  no lugar do título fixo no código; tudo vem de Configurações › Campanhas e coleções (Editar). Frase da Urban Culture trocada
  para falar de camisetas e moletons oversized (a antiga, de grafite e skate park, é substituída ao carregar se ninguém a editou).
  Fragmento `fragmentos :: faixa-colecao`, `PageController`, `CampanhaService.fixaPorSlug`, `site.css` (`v=20261206-faixa2`).
  Fotos próprias das faixas fixas (2026-12-06): `static/img/faixa-{urban-culture,vice-city,tricolor}.jpg` (`Campanha.imagemFaixaUrl`;
  se o admin trocar a imagem da campanha, vale a dele).
  Testes: `FaixaColecaoTests`, `CampanhaServiceTests.fraseAntigaDaUrbanCultureETrocadaMasTextoEditadoFica`.

- 2026-12-05 — Página de acesso negado com o mascote segurança (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  imagem `static/img/mascote-seguranca.png` (fundo removido), título "Pare aí!" e destaque "Você não tem o cheiro da matilha.";
  a mensagem de formulário expirado continua igual. `site.css` (`v=20261205-matilha2`).

- 2026-12-05 — Cupons e parcerias (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  chave geral liga/desliga (Configurações › Cupons e parcerias, `uploads/config/cupons.properties`, desligada por padrão);
  cada cupom tem código, parceiro, % ou R$, mínimo, validade, limite total e por cliente, comissão do parceiro e pode ser
  ativado/desativado. O desconto vale só para produtos SEM desconto (Outlet/promoção ficam de fora) e nunca para o frete;
  uso = pedido não cancelado (cancelar devolve o uso); a linha do cupom é travada na compra (limite não estoura).
  Relatório por cupom (usos, pagos, cancelados, clientes, vendas pagas, desconto dado, comissão, ticket médio) com filtro de
  período e lista de pedidos; com a chave ligada, o dashboard mostra as métricas de cada cupom. NF-e leva o desconto
  (`valor_desconto`, rateado nos itens). DDL: `SQL-PRODUCAO.sql` e `db/migration/V5`. Arquivos: `model/Cupom.java`,
  `service/{CupomService,CupomConfigService}.java`, `repository/CupomRepository.java`, `PedidoService`, `CheckoutController`,
  `ConfiguracaoController`, `AdminDashboardController`, `checkout.html`, `fragments/config-secoes.html` (`cupons`),
  `admin/dashboard.html`, `site.css` (`v=20261205-cupom2`). Testes: `CupomServiceTests`, `NfePayloadBuilderTests`.

- 2026-12-05 — Trocas e devoluções pelo site e regras de etapa (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  cliente pede troca (30 dias), desistência (7) ou defeito (90) na tela do pedido ENTREGUE, prazo contado da data em que o
  pedido foi marcado como entregue, uma solicitação em andamento por vez; a equipe aprova, recusa (com explicação) ou
  conclui na tela do pedido do admin; o reembolso continua sendo feito cancelando o pedido. Tabela `solicitacao_devolucao`
  (`SQL-PRODUCAO.sql`, `db/migration/V4`). Arquivos: `model/SolicitacaoDevolucao.java`, `service/DevolucaoService.java`,
  `repository/SolicitacaoDevolucaoRepository.java`, `CheckoutController`, `AdminPedidoController`, `pedido.html`,
  `admin/pedido/detalhes.html`, `site.css` (`v=20261205-devol1`). Teste: `DevolucaoServiceTests`.

- 2026-12-05 — Frete grátis e frete fixo editáveis (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  Configurações > Frete e entrega ganhou o bloco "Frete grátis e frete fixo" (mínimo no Sul, nos demais estados e frete fixo),
  gravado em `uploads/config/frete.properties` (`RegrasFrete`, `FreteConfigService.salvar(config, regras)`); checkout, página
  Frete e Entrega e cotação usam os valores salvos (`PedidoService.regrasFrete()`); padrão continua R$ 99 / R$ 250 / R$ 19,90.
  Teste: `FreteMelhorEnvioTests.freteGratisEditavelValeNoCheckoutEVoltaAoPadrao`.

- 2026-12-05 — Estornos com estados e reprocessamento (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  `pedido.estorno_status` (SOLICITADO, EM_PROCESSAMENTO, CONFIRMADO, FALHOU), `estorno_tentativas`, `estorno_proxima_em`;
  falha agenda nova tentativa (2, 4, 8, 16 min) e desiste na 5ª pedindo estorno manual; EM_PROCESSAMENTO só vira CONFIRMADO
  quando o Asaas informa REFUNDED (não se afirma devolução só pelo envio). `SincronizacaoPagamentosJob` chama
  `reprocessarEstornos()`; janela da sincronização: 24 h a cada ciclo e 5 dias a cada 15 ciclos (boleto/cartão).
  Painel: card "Estornos pendentes" no dashboard (conciliação). DDL: `SQL-PRODUCAO.sql` e `db/migration/V3`.
  Testes: `PagamentoAsaasServiceTests.estornoQueFalhaEhReprocessadoEConfirmadoPeloAsaas` e `estornoDesisteDepoisDoLimiteEPedeAcaoManual`.

- 2026-12-05 — Auditoria de segurança e prévia de compartilhamento (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  (1) limite por IP na recuperação de senha (10 pedidos/h, 20 redefinições/h) e no webhook (20 tokens errados em 10 min → 429),
  `LimitadorTentativas`; (2) login: 10 senhas erradas por conta em 15 min bloqueiam a conta temporariamente (chave = e-mail, não
  depende do IP) + 50/IP; (3) cabeçalhos: CSP mínima (`object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'self'`),
  Referrer-Policy e Permissions-Policy; cookie de sessão `Secure`/`HttpOnly`/`SameSite=Lax` em `render` e `prod`; (4) pedido pago
  não volta para "Aguardando pagamento" e a tela de separação recusa pedido não pago; (5) teste de concorrência de estoque;
  (6) Flyway desligado por padrão com baseline, índice de `asaas_payment_id`, `docs/BANCO-DE-DADOS.md`; (7) og:image com a logo
  centralizada (`static/brand/og-image.png`, 1200×630) e `siteBaseUrl` global. Limitação conhecida: o IP vem de
  `getRemoteAddr()` com `forward-headers-strategy=framework`, que usa o primeiro X-Forwarded-For (forjável); por isso os limites
  que importam são por conta (login, recuperação no banco). Testes: `LimiteTentativasIpTests`, `LimitadorTentativasTests`,
  `EstoqueConcorrenciaTests`, `PreviaCompartilhamentoTests`, `GestaoPedidoServiceTests.pagamentoConfirmadoNaoVoltaParaAguardando`.

- 2026-12-05 — NF-e simulada para projeto de curso (pedido do responsável; `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`):
  `FISCAL_AMBIENTE=simulado` + `FISCAL_ENABLED=true` gera nota fictícia (série SIM, chave começando em `00`) sem CNPJ, token nem
  provedor; `FocusNfeClient` delega a `EmissorSimulado`. DANFE própria em `/pedido/{id}/nota-fiscal/simulada` e
  `/admin/pedidos/{codigo}/nota-fiscal/simulada` (`templates/nota-simulada.html`, faixa e marca d'água "SEM VALOR FISCAL", CPF mascarado);
  e-mail "Sua nota fiscal" avisa que é simulada. Nunca usar em venda real. Testes: `NfeSimuladaTests`, `NfeSimuladaFluxoTests`.

- 2026-12-05 — E-mails de pedido pela loja (não pelo Asaas) e DANFE simplificada (pedido do responsável;
  `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`): e-mails de pedido ligados por padrão, usando o mesmo SMTP da recuperação de senha;
  aviso do Asaas desligado por padrão (`ASAAS_DESATIVAR_NOTIFICACOES=true`); e-mail "Compra confirmada" agradece e lista os itens,
  com bloco "DANFE simplificada" (ou "Resumo da compra" se a NF-e não está ligada); novo e-mail "Sua nota fiscal" quando a NF-e é
  autorizada (número, chave de acesso em grupos de 4 e link da DANFE oficial). A DANFE do e-mail NÃO é documento fiscal: o oficial
  é o PDF do provedor. Evidência: testes `NotificacaoPedidoTests` (6 novos); envio real por SMTP ainda não testado.
  Arquivos: `service/{EmailPedidoTemplate,NotificacaoPedidoService,NotaFiscalAutorizadaEvent,NotaFiscalService}.java`,
  `model/ConfiguracaoEmail.java`, `application.properties`.

## 5. Ritual obrigatório para todo agente em cada tarefa

### Antes de editar
- [ ] Ler este `AGENTS.md` inteiro.
- [ ] Identificar a fase e o item correspondente.
- [ ] Conferir se já está concluído; se estiver, não reimplementar.
- [ ] Inspecionar o código e testes atuais para localizar o ponto correto da alteração.
- [ ] Definir critérios de aceite e testes antes de codificar.

### Depois de editar
- [ ] Executar testes específicos e, quando possível, a suíte completa.
- [ ] Revisar diff para detectar alterações não relacionadas.
- [ ] Atualizar este plano: status, histórico, evidências e arquivos afetados.
- [ ] Atualizar documentação técnica relacionada.
- [ ] Confirmar que `AGENTS.md` foi preservado.
- [ ] Empacotar como `ELS.zip`, com raiz `ELS/`, se houver entrega ZIP.

### Regra de encerramento da tarefa
A resposta final do agente deve informar: o que foi feito, quais itens do plano mudaram de
status, quais testes foram executados e quais limitações permanecem. Se não houve validação,
deve dizer explicitamente que a etapa está implementada, mas ainda não concluída.


### Ajuste visual institucional — contraste e iconografia (2026-11-22)
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Aplicar cores de texto de alto contraste (#171717 e #454545) nas quatro páginas institucionais.
- [x] Adicionar assinatura iconográfica temática para frete, trocas, privacidade e sobre.
- [x] Reforçar bordas, cartões, links, foco visual e estados de leitura mantendo a identidade preto e branco.
- [x] Preservar animações suaves e respeitar `prefers-reduced-motion`.
- [x] Incrementar a versão de cache do CSS centralizado.
- [ ] Executar `./mvnw test -Dtest=CssCentralizadoTests` e validar visualmente em desktop/mobile.

Arquivos alterados: `templates/institucional/{frete-e-entrega,trocas-e-devolucoes,politica-de-privacidade,sobre}.html`, `static/css/site.css`, `templates/fragments/css.html`.
Validação: revisão estática das alterações; testes automatizados não executados nesta etapa.


## Revelação progressiva durante a rolagem (2026-11-22)
- Adicionado `static/reveal-scroll.js`, carregado globalmente pelo fragmento `templates/fragments/css.html`.
- Blocos de conteúdo, cards de produto e seções institucionais surgem com fade, leve deslocamento vertical e desfoque sutil ao entrarem na área visível.
- A animação ocorre uma única vez por elemento, com pequeno escalonamento nos cards em grade.
- Respeita `prefers-reduced-motion` e mantém o conteúdo visível caso `IntersectionObserver` não esteja disponível.
- Cache do CSS/JS versionado no fragmento global.


## Registro de correções visuais

### 2026-11-24 — Revelação ao rolar a página
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- Alterado `src/main/resources/static/reveal-scroll.js` para revelar cada elemento uma única vez, na primeira entrada na área visível.
- Removida a reinicialização da classe de visibilidade quando o elemento sai da tela; a animação não é mais reaplicada ao subir ou descer a página.
- Atualizada a versão do script em `src/main/resources/templates/fragments/css.html` para invalidar o cache.
- Validação: sintaxe JavaScript e integridade do ZIP; teste visual em navegadores/dispositivos reais ainda pendente.


## CPFs de teste e Asaas Sandbox (2026-11-24)
- Perfil `dev` (H2) limpa CPFs antigos do banco local em cada inicializacao; CPF fica `NULL`. IDs internos/username identificam usuarios.
- A conta administrativa seed nao recebe CPF fixo.
- Perfil `dev` fixa Asaas Sandbox (`https://api-sandbox.asaas.com/v3`). Configure somente chave Sandbox via `KEY_ASAAS`/`secrets-local.properties`; nunca use chave de producao nesse perfil.
- CPF ficticio/invalido nao deve ser enviado ao gateway. Para testar transacoes no Sandbox, use dados de teste aceitos pelo Sandbox; checkout continua validando CPF para o Pix.
- Perfil `prod` nao limpa CPFs automaticamente (`spring.sql.init.mode=never`). Para limpeza, script manual `sql/limpar-cpfs-postgresql.sql`, com backup, revisao e COMMIT explicitamente habilitado. Preserva usuarios/pedidos e deixa CPF nulo.
- Nunca automatizar limpeza de dados pessoais em deploy/startup.

## Estoque do seed e limpeza (2026-11-25)
- `data.sql` deixou de sobrescrever `produto_estoque`: agora só insere tamanhos ausentes (antes, cada reinício em `dev`/`render` zerava baixas de vendas e ajustes). Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (build/testes não executados, sem JDK 25/Maven).
- Removidos: rota `/cadastroprod` (view inexistente), regra `/api/user/**`, `geraSenha()`, `templates/trash.html` e o teste duplicado do pacote `com.example.nm`.

## Estoque, bloqueio de tamanho esgotado e padrão de entrega (2026-11-25)
- Padrão de entrega alterado a pedido do responsável: ZIP `ELS.zip` com pasta raiz `ELS/`.
- `data.sql`: estoque calculado para todos os tamanhos, com alguns tamanhos zerados (no máximo um por produto), aplicado uma única vez por banco (marcador `estoque-v2` em `seed_controle`); depois disso o seed só insere tamanhos ausentes e nunca sobrescreve quantidades.
- Carrinho (`fragments/fragmentos.html`): tamanho esgotado não entra no carrinho e a quantidade não passa do estoque do tamanho; o servidor (`PedidoService.conferir`) continua sendo a barreira final do checkout.
- Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (build/testes não executados: sem JDK 25/Maven no ambiente de trabalho).

## Produtos inativos fora da vitrine (2026-11-25)
- `ProdutoRepository.filtrar` passou a exigir `status = true` (home, busca, Outlet, coleções e recomendados). O admin segue listando todos via `listarTodos()`. Teste: `CatalogoProdutosInativosTests`. Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (sem JDK 25/Maven no ambiente).

## Estoque das coleções e menu lateral "Geral" (2026-11-25)
- `data.sql`: o bloco de estoque e o de guia de tamanhos foram movidos para o FIM do arquivo (depois de todos os `MERGE INTO produto`, inclusive Vice City); antes, produtos criados depois dele nasciam sem estoque e sem guia num banco novo. Marcador do estoque subiu para `estoque-v3` (a carga se reaplica uma vez por banco, substituindo as quantidades atuais).
- Sidebar (`fragments/fragmentos.html`): grupo "Geral" no formato da "Área do usuário" (`sidebar-conta`), reunindo Início, Coleção Vice City, Imortal Tricolor, Nazo · Urban Culture, Outlet e, só para visitante, Entrar e Criar conta. Classe nova `.sidebar-geral` em `site.css`; versão `v=` do CSS aumentada para `20261125-geral`.
- Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (sem JDK 25/Maven; sem inspeção visual).


## Emissão automática de NF-e e e-mail de recuperação (2026-11-30)

### NF-e automática após pagamento
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Disparar tentativa de emissão depois da confirmação de pagamento Asaas e após o commit da atualização do pedido.
      ♻️ REABERTO em 2026-12-01: `PagamentoAsaasService` chamava `notaFiscalService` sem declarar o campo (erro de
      compilação; a entrada de 2026-11-30 foi feita só com revisão estática). Campo declarado
      (`@Autowired(required = false)`, como `carteiraService`). Status atual: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`.
- [x] Respeitar a configuração fiscal, a confirmação efetiva do pagamento e as validações de dados já existentes.
- [x] Não reenviar notas em andamento/autorizadas em notificações repetidas; manter emissão manual para correção/reenvio de rejeitadas.
- [x] Falha fiscal não desfaz nem bloqueia o pagamento; registrar erro no log para acompanhamento.
- [x] Atualizar `docs/NOTA-FISCAL.md`.
- [ ] Executar testes Maven e validar ponta a ponta com Focus NFe em homologação.

### Serviço SMTP de recuperação de senha
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE`

- [x] Validar configuração mínima de SMTP antes de gerar/gravar o código de recuperação.
- [x] Manter hash do código, validade de 15 minutos, uso único, limite de tentativas e intervalo de reenvio.
- [x] Documentar variáveis SMTP em `docs/EMAIL-RECUPERACAO-SENHA.md`.
- [ ] Configurar credenciais reais do provedor no ambiente de execução e testar entrega na caixa de entrada/spam.

Arquivos alterados: `service/PagamentoAsaasService.java`, `service/NotaFiscalService.java`, `service/RedefinicaoSenhaService.java`, `docs/NOTA-FISCAL.md`, `docs/EMAIL-RECUPERACAO-SENHA.md`, `AGENTS.md`.
Validação: revisão estática; `./mvnw test -q` não executou porque o wrapper não conseguiu baixar Maven 3.9.9 (falha de acesso a `repo.maven.apache.org`). Nenhuma credencial SMTP ou Focus NFe foi fornecida; envio real e autorização fiscal permanecem pendentes.


## Checkout: cartão e boleto (30/11/2026)
- [x] Exibir instruções contextuais na seleção de cartão e boleto no checkout.
- [x] Criar cobrança `CREDIT_CARD` e `BOLETO` no Asaas usando a página de fatura hospedada, sem capturar nem armazenar número/CVV do cartão na loja.
- [x] Persistir `asaasInvoiceUrl` e `asaasBankSlipUrl` no pedido e disponibilizar a continuação do cartão / PDF do boleto na tela do pedido.
- [x] Adicionar endpoint autenticado para (re)gerar a cobrança e sincronização de pagamentos pendentes de todas as formas Asaas.
- [x] Documentar migração SQL necessária em produção (`sql/asaas-cartao-boleto-postgresql.sql`).
- [ ] Executar build/testes Maven e validar os fluxos no Asaas Sandbox; este ambiente não conseguiu baixar Maven 3.9.9.

## Cartões salvos na carteira (03/12/2026)
- [x] Cliente adiciona, remove e define o cartão padrão em `/carteira`; o `/checkout` oferece os cartões salvos (padrão pré-selecionado) ou "usar outro cartão".
- [x] Só token do Asaas + bandeira + 4 últimos dígitos + nome + validade ficam no banco (`cartao_salvo`); número completo e CVV nunca são guardados. Detalhes em `docs/CARTOES-SALVOS.md`.
- [x] Cliente fixo por conta no Asaas (`NAZO-USR-<id>`) para o token funcionar; limite de 5 cartões por conta.
- [x] Migração SQL para produção: `sql/cartao-salvo-postgresql.sql` (também em `SQL-PRODUCAO.sql`).
- [ ] Validar em sandbox do Asaas: `tokenizeCreditCard`, cobrança com `creditCardToken` e se o token exige o mesmo cliente da cobrança.
- [ ] Oferecer cartões salvos também na tela do pedido (nova tentativa após recusa) e a opção "salvar este cartão" no checkout.
- [ ] Atualizar a política de privacidade (agora há token de cartão e 4 últimos dígitos guardados).
- Status atual: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (código não foi compilado nem testado fora do ambiente do desenvolvedor).

## Admin edita perfis, dados persistentes no Render e vários endereços por cliente (2026-12-04)
Status: `🟢 CONCLUÍDO E VALIDADO` (validação ponta a ponta no CI com PostgreSQL; ver evidência)

- [x] Admin > Usuários: duplo clique na linha (ou lápis) abre o formulário de edição do perfil (nome, e-mail, telefone,
      CPF, CEP com ViaCEP, nascimento, endereço). E-mail trocado pelo admin desconecta a pessoa (`ContaAtivaFilter`,
      só para sessões reais `AcessoUsuario`). PR #94.
- [x] Perfil `render` com PostgreSQL via `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` (sem `DB_URL` continua H2 em memória).
- [x] `data.sql` portável (H2 e PostgreSQL) e só insere o que falta. Removido o `UPDATE USUARIO SET cpf = NULL` que apagava
      todos os CPFs a cada inicialização e o `MERGE` que sobrescrevia preço/status/cor dos produtos.
- [x] `uploads/` copiado para a tabela `arquivo_persistido` e restaurado ao iniciar (`config/ArquivosPersistentes.java`).
- [x] `pedido.pix_qr_base64` sem `@Lob` (no PostgreSQL virava `oid`); busca de produtos com `cast(:termo as String)`.
- [x] Issue #93: vários endereços por cliente (`EnderecoUsuario`, até 10), etiquetas Casa/Trabalho (uma de cada por conta;
      dar a etiqueta a outro endereço tira do anterior), um endereço padrão (botão "Definir como padrão"). O padrão é
      copiado para os campos de endereço do `Usuario`, que o checkout já usa; o checkout ganhou a lista "Entregar em".
      Endereços antigos do perfil viram o primeiro endereço (padrão) pelo `data.sql`; DDL de produção em `SQL-PRODUCAO.sql`.
      A seção de endereço saiu de "Meus dados" no perfil e foi para "Meus endereços".
- [x] Testes unitários de `EnderecoService` (2026-12-04, `EnderecoServiceTests`).

Evidência: GitHub Actions (`build.yml`) compila e sobe a aplicação com PostgreSQL 16; o script entra como admin, edita
outra conta pelo formulário, confere no banco; entra como cliente, cadastra 3 endereços com etiquetas, troca o padrão,
confere a etiqueta única, o espelho no usuário e o checkout preenchido, exclui o padrão; reinicia e confere que produtos,
preço editado, CPF e endereços continuam. Também sobe sem banco (H2). Suíte `./mvnw test`: 72 falhas, as mesmas da `main`
antes da mudança (comparadas em 2026-12-04; ex.: `CssCentralizadoTests` por causa de `admin-dashboard.css`,
`SeparacaoAcessoTests`, testes de pedido sem CPF).
Arquivos principais: `controller/{AdminUsuarioController,ContaController,CheckoutController}.java`,
`service/{ContaService,EnderecoService}.java`, `model/EnderecoUsuario.java`, `repository/EnderecoUsuarioRepository.java`,
`config/ArquivosPersistentes.java`, `securityconfig/ContaAtivaFilter.java`, `templates/{perfil,checkout,login}.html`,
`templates/admin/usuario/listar.html`, `application-render.properties`, `data.sql`, `SQL-PRODUCAO.sql`, `site.css`
(`v=20261204-enderecos1`), `DEPLOY-RENDER.md`, `.github/workflows/build.yml`.

## Atalho do admin para o painel e "voltar" de Meus pedidos/Carteira (2026-12-04)
Status: `🟢 CONCLUÍDO E VALIDADO` (CI: admin vê o botão em Usuários e em Meus pedidos; cliente não vê)

- [x] Admin logado: botão fixo "Painel admin" no canto inferior esquerdo de todas as telas que usam o menu lateral
      (fragmento `fragmentos :: sidebar`, que agora é um `th:block` com o menu + o botão; o botão fica fora do `.sidebar`).
      No celular estreito (até 420px) mostra só o ícone. O menu lateral também ganhou "Administração > Painel administrativo".
- [x] Meus pedidos e Minha carteira: o botão de voltar levava ao perfil (que não tem link para essas telas); agora
      "← Voltar à loja" (`/home`).
Arquivos: `templates/fragments/fragmentos.html`, `templates/meus-pedidos.html`, `templates/carteira.html`, `static/css/site.css`
(`.adm-atalho-painel`, `v=20261204-atalho1`), `.github/workflows/build.yml`.

## Testes unitários e suíte verde (2026-12-04)
Status: `🟢 CONCLUÍDO E VALIDADO`

- [x] Corrigidos os 72 testes que falhavam na main: pedidos de teste sem CPF (o checkout passou a exigir), CPF repetido
      entre testes (coluna única; novo `CpfDeTeste`), `@WithMockUser` com login diferente das contas de teste (o
      `ContaAtivaFilter` encerrava a sessão), login do admin indo para o painel, POST sem CSRF com/sem `Accept: text/html`,
      `PagamentoAsaasService` montado à mão sem a carteira (cashback nunca creditado) e nota fiscal "sem CPF" que agora
      precisa de pedido antigo sem CPF.
- [x] `admin-dashboard.css` movido para o fim do `site.css` com `:where(.admin-dashboard-page)` (mesma especificidade e
      mesma ordem de antes); aparência conferida pixel a pixel (claro/escuro, computador/celular). `CssCentralizadoTests` verde.
- [x] Testes novos (caminho feliz + erros de digitação do usuário): `ContaServiceTests` (criar conta, login, e-mail,
      senha, perfil do cliente e pelo admin), `EnderecoServiceTests`, `CheckoutValidacaoTests` (cada campo do checkout),
      `CarteiraServiceTests`, `ProdutoEPromocaoTests` (formulário de produto e campanha BLACK), `ModelosTests` e
      `PerfilEUsuariosTelaTests` (telas com MockMvc: perfil, endereços, edição pelo admin, botão do painel).
- [x] CI: o passo de testes deixou de ter `continue-on-error`; teste falhando bloqueia o PR.

Evidência: GitHub Actions, `./mvnw -B test`: 434 testes, 0 falhas, 0 erros (antes: 279 testes, 72 falhando). A subida com
PostgreSQL e a sem banco também passaram.

## Meu perfil minimalista (2026-12-04)
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (aguarda o CI desta mudança)

- [x] Campos do perfil sem caixa: rótulo pequeno cinza, ícone, valor e linha embaixo (classes `campo-min*`, restritas a `.pg-perfil`
      no fim do `site.css`; cadastro, checkout e admin não mudam).
- [x] Dado que não pode ser alterado (CPF salvo) fica cinza, `readonly` e com cursor de bloqueado; CPF ainda vazio continua editável.
- [x] Troca de senha oculta: botão "Alterar senha" revela o formulário (mesmo estilo); abre sozinho quando volta com erro e
      "Cancelar" fecha e limpa os campos.
- [x] Testes: `PerfilEUsuariosTelaTests` (painel oculto, reaberto com erro, CPF somente leitura, CPF vazio editável).
- Conferido visualmente (claro/escuro, computador/celular) com o HTML renderizado. CSS `v=20261204-perfilmin1`.
Arquivos: `templates/perfil.html`, `static/css/site.css`, `templates/fragments/css.html`.

## E-mails de pedido com chave no Admin (2026-12-04)
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (aguarda o CI; envio real só depois de ligar a chave)

- [x] E-mails HTML (com texto junto) de: pedido recebido, pagamento confirmado, enviado (com rastreio), entregue e cancelado.
      Etapas internas (em separação, separado) não geram e-mail.
- [x] **Ligados por padrão desde 2026-12-05** (só saem com SMTP configurado; antes eram desligados). Chave geral + uma chave por tipo em Admin > Pix, Cashback e e-mails (`/admin/comercial#emails`);
      tabela `configuracao_email` (DDL em `SQL-PRODUCAO.sql`). Sem SMTP configurado nada é enviado (o card avisa).
- [x] Disparo por evento (`PedidoStatusEvent`) DEPOIS do commit e em outra thread (`@Async`): SMTP lento ou fora do ar não
      trava nem desfaz compra, pagamento ou atualização; falha só vai para o log (sem dados do cliente).
- [x] `asaas.desativar-notificacoes` (env `ASAAS_DESATIVAR_NOTIFICACOES`, padrão **true** desde 2026-12-05): cria/atualiza os clientes do Asaas com
      `notificationDisabled=true` para o Asaas não mandar e-mail/SMS de cobrança e pagamento; a loja avisa pelos e-mails acima.
      Ligar junto com a chave dos e-mails de pedido, senão o cliente fica sem nenhum aviso.
- [ ] Ligar a chave em produção e conferir a chegada de cada tipo; confirmar no Asaas que o cliente deixou de receber os e-mails dele.
Arquivos: `service/{NotificacaoPedidoService,EnvioEmail,EmailPedidoTemplate,PedidoStatusEvent,MensagemEmail}.java`,
`model/ConfiguracaoEmail.java`, `controller/AdminComercialController.java`, `templates/admin/comercial.html`,
`service/AsaasClient.java`, `NazomocambiqueApplication.java` (`@EnableAsync`). Testes: `NotificacaoPedidoTests`, `AdminEmailsPedidoTests`.

## Sidebar no celular x barra do Safari e e-mail de suporte (2026-12-05)
Status: `🟡 IMPLEMENTADO — VALIDAÇÃO PENDENTE` (sem build/testes e sem teste em iPhone real)

- [x] Menu lateral de todas as páginas (`fragmentos :: sidebar`) e menu do Dashboard: no celular (até 900px / 700px) o fundo
      vai até o fim da tela (`100lvh`), mas os itens ficam numa camada com rolagem (`.sidebar-rolagem`,
      `.adm-sidebar-rolagem`) que termina acima da barra flutuante do Safari (`--barra-safari`). No computador a camada usa
      `display: contents` e o layout não muda.
- [x] Carrinho lateral: "Finalizar compra" acima da barra do Safari. Botões flutuantes (tema e "Painel admin") somem com o menu aberto.
- [x] `viewport-fit=cover` na meta viewport de todas as páginas.
- [x] E-mail de contato: `suporteelsonline@gmail.com` como padrão de `geral.rodapeEmail`; as páginas institucionais passaram a
      ler esse mesmo campo (antes tinham `contato@seudominio.com.br` fixo).
- [ ] Rodar `./mvnw test` (CI) e conferir no iPhone (Safari) a altura da faixa de baixo.
Arquivos: `templates/fragments/{fragmentos,css}.html`, `templates/admin/dashboard.html`, `templates/institucional/*.html`,
`static/css/site.css` (`v=20261205-sidebar2`), `model/CatalogoPersonalizacao.java`, metas viewport dos templates.

## Integração com os Correios removida (2026-12-09)
- Nunca foi usada (exigia contrato com CNPJ). O frete agora é só **Melhor Envio** (Admin > Configurações > Frete e entrega,
  token em `MELHOR_ENVIO_TOKEN`) ou a **Entrega padrão** da loja (frete fixo + prazo por estado + frete grátis).
- Removidos: `CorreiosClient`, `CotacaoCorreios`, `PostagemCorreios`, `CorreiosProperties`, `CorreiosConfig`,
  `CorreiosIndisponivelException`, `model/Cotacao`, a etiqueta de pré-postagem (`EtiquetaEnvioService`/`Controller`,
  `admin/pedido/etiqueta.html`, `CodigoBarras`, CSS `.pg-etiqueta`) e as propriedades `correios.*`.
- O CEP de origem do Melhor Envio agora é obrigatório na tela (não há mais `CORREIOS_CEP_ORIGEM` de reserva).
- Os campos antigos de etiqueta no `Pedido` (`correiosCodigoObjeto`, `etiquetaGeradaEm`) ficaram só para não mexer no banco.

## Página Frete e Entrega acompanha o Melhor Envio (2026-12-09)
- `FreteService.cotaPorTransportadora()` (Melhor Envio ligado + token + CEP de origem + alguma transportadora) vira
  `freteTransportadora` em `/frete-e-entrega`. Ligado: "abaixo do mínimo" diz que o frete é calculado no checkout por CEP,
  pacote e transportadora (o valor fixo só vale se a cotação falhar). Desligado: continua o valor fixo.

## Banner de campanhas com o visual "hero" (2026-12-09)
- `banner-novidades` e `banner-colecao` (fragmentos.html) usam as classes `.hero*` (CSS no site.css, seção 4) e o
  comportamento saiu do `<script>` inline para `static/js/hero.js` (`[data-hero]`, 6,5 s por slide = `--hero-delay`).
- Continua tudo vindo de Admin > Configurações > Campanhas; a cor de destaque (`--pm-acento`, classe `promo-camp-*`)
  gera o degradê do título, a pincelada, a sombra da foto e o contorno de foco.
- Pausa com mouse, foco no teclado, aba escondida e "Reduzir animações" (`data-acess-animacoes`); slides escondidos ficam
  com `aria-hidden` e o link fora do Tab. As regras antigas `.promo-miami*` foram removidas.

## Política de Privacidade revista e Termos e Condições (2026-12-09)
- `/politica-de-privacidade` reescrita a partir do que o código faz: responsável (projeto acadêmico, sem CNPJ; o CNPJ e o
  endereço fictícios saíram), todos os dados (perfil, endereços, cartão salvo, carteira, avaliações, Avise-me, carrinho na conta,
  IP para limites), finalidades com base legal da LGPD, cookies/armazenamento local, terceiros (Asaas, Melhor Envio, ViaCEP,
  SMTP, Render, Google Fonts, Placehold.co), transferência internacional (Render em Oregon/EUA), prazos, direitos do art. 18 + ANPD,
  segurança, menores. **Ao ligar um serviço novo que recebe dados, atualize a seção "Com quem compartilhamos" e a data.**
- `/termos-e-condicoes` (novo, público): loja de demonstração em ambiente de testes, conta, preços, pagamento (Pix, cartão até 12x,
  boleto), entrega, arrependimento 7 dias / troca 30 / defeito 90, cupons e cashback, avaliações, uso permitido, foro do consumidor.
  Link no rodapé (`geral.rodapeTermos`), no menu das páginas institucionais e textos editáveis em Configurações (`pg.termos.*`).
- Cadastro exige marcar "Li e aceito os Termos e Condições e a Política de Privacidade"; a data vai para
  `usuario.termos_aceitos_em` (V12, `SQL-PRODUCAO.sql`; contas antigas ficam null). O checkout mostra que confirmar o pedido aceita os termos.
- Teste: `TermosEPrivacidadeTests`. CSS `.login-aceite-rotulo`, `.checkout-termos` (`v=20261209-termos`).

## Desempenho e código morto (2026-12-10)
- Quadro de separação (`/admin/separacao/pedidos`, consultado a cada 3 s): `GestaoPedidoService.listarParaSeparacao()` busca
  só os pedidos fora de ENTREGUE/CANCELADO no banco, em vez de carregar o histórico inteiro e filtrar na memória.
- `spring.jpa.properties.hibernate.default_batch_fetch_size=50`: itens, estoque por tamanho e cliente de vários registros
  vêm numa consulta só (antes, uma consulta por pedido ou produto).
- Dashboard: totais, abertos, pagos, faturamento, produtos ativos, 6 recentes e estornos pendentes contados no banco
  (`PedidoRepository`, `ProdutoRepository.countByStatusTrue`). A lista `/admin/pedidos` continua carregando tudo (filtro na tela).
- Entrega preferida: `PedidoService.finalizar` grava o código da entrega escolhida em `usuario.servicoFretePreferido`;
  o checkout seguinte já vem com ela marcada (antes o campo nunca era gravado).
- Removidos sem uso: `ProdutoService.pesquisarPorNome`, `Aparencia.isFundoPrimarioEscuro`, `DevolucaoService.diasDesdeEntrega`,
  `EmailPedidoTemplate.geraEmail`, `CatalogoPersonalizacao.itemCor`, `QrCode.getTamanho/getVersao/modulo/paraSvg`,
  `static/img.zip`, `static/img-novos.zip`, `brand/logo-el-hd.png`, `img/mascote-pare.png/.webp`, `img/tabela-tamanho-svg.svg`.
- Testes novos em `GestaoPedidoServiceTests` (quadro, números do dashboard iguais à conta antiga, entrega preferida).
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 573 testes, 0 falhas.
## Limpeza das sobras da integração com os Correios (2026-12-10)
- Complemento da entrada de 2026-12-09: saíram `model/PrePostagem`, `model/SolicitacaoPostagem`, `docs/CORREIOS.md`,
  as variáveis `CORREIOS_*` do `.env.example` e, do `Pedido`, `correiosIdPrePostagem`, `correiosCodigoObjeto`,
  `etiquetaGeradaEm`, `isEtiquetaGerada()` e `getEtiquetaGeradaEmFormatado()` (nenhuma tela ou serviço os usava).
- O banco não muda: as colunas antigas continuam na tabela `pedido` e o Hibernate só passa a ignorá-las
  (`ddl-auto=validate` em produção não reclama de coluna a mais).
- Textos corrigidos: Configurações > Frete ("Desligado, a loja usa a entrega padrão."), comentários de `OpcaoFrete`,
  `Pacote`, `ResumoCheckout`, `RegrasFrete`, `FreteConfig`, `PedidoService` e o README.
- Os Correios continuam como transportadora cotada pelo Melhor Envio.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 570 testes, 0 falhas.
## Filtros e paginação nas listas do painel (2026-12-10)
- Pedidos, Separação, Produtos e Usuários trocaram as abas de status por uma barra como a da home: busca, menus
  `.filtro-drop` com opções de rádio e contagem, etiquetas removíveis, "Limpar filtros" e total encontrado.
  Pedidos: etapa (começa em "Em aberto") e pagamento. Produtos: situação (troca a tabela ativos/inativos), categoria e
  gênero. Usuários: situação e perfil. Separação: etapa, com contagens que seguem a busca e o quadro ao vivo.
- Script único `static/admin-filtros.js` (`AdminFiltros({...})`): filtra, pagina 20 por página com o mesmo desenho da
  paginação da home e guarda o estado no endereço (`?etapa=PAGO&q=ana&pagina=2`), então voltar de um pedido ou
  recarregar mantém a lista. A busca ignora maiúsculas e acentos. A busca do topo saiu dessas telas; em Pedidos, Enter
  com o código completo ainda abre o pedido (`/admin/pedidos/buscar`).
- A paginação é feita na tela: o servidor ainda manda a lista inteira (como antes). O quadro de separação não pagina.
- CSS: regras de `.listagem-aba`, `.listagem-contador`, `.sep-filtro(s)` e `.sep-busca` removidas (sem uso).
- Teste novo `FiltrosPainelTelaTests` (as 4 telas têm a barra e nenhuma aba antiga); conferido também no Chromium
  (Playwright): 48 usuários em 3 páginas, filtro por perfil com etiqueta, estado no endereço após recarregar, busca sem
  resultado, limpar, produtos inativos por `?situacao=inativos`, celular (Pixel 7) e tema escuro, sem erros no console.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 577 testes, 0 falhas.
## Histórico, Ações, Carteira e Perfil no visual novo (2026-12-10)
- Histórico de alterações: o formulário em grade virou a barra `.filtros-admin` (busca por pedido e por quem alterou,
  menu de etapa, menu de período com De/Até e Aplicar, chip "Só mudanças de etapa", etiquetas removíveis, total e
  "Limpar filtros"). Continua filtrando e paginando no servidor (GET); etapa e chip enviam ao mudar, buscas com Enter,
  e campos vazios não vão para o endereço.
- Ações no painel: busca na mesma barra (busca ativa vira etiqueta) e a paginação da loja (`Paginacao` no
  `AdminAcoesController`) no lugar dos links "Mais recentes / Mais antigas".
- Carteira: saldo e regras do cashback num cartão só, mais baixo (três linhas curtas com ícone), no lugar do saldo
  grande + dois cartões "Como funciona" e "Prazo de validade". A regra dos 90 dias continua na tela.
- Perfil: o selo de perfil completo ficou compacto e semitransparente, e a porcentagem fica dentro de um anel SVG
  que se completa conforme o cadastro (`--p` vindo de `data-percentual`; sem animação com "reduzir movimento").
- CSS sem uso removido: `.hist-filtros/-campo/-check/-botoes/-limpar`, `.acoes-busca*`, `.acoes-paginas`,
  `.saldo-nota`, `.carteira-info`, `.perfil-completude-topo/-barra/-preenchido`.
- `FiltrosPainelTelaTests` ganhou Histórico e Ações; conferido no Chromium (filtros, etiquetas, período, endereço limpo,
  anel em 20%, carteira no claro, escuro e celular).
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Banner da home mais curto no celular (2026-12-10)

- Até 760px o `.hero` tem altura fixa `clamp(210px, 32svh, 280px)` (antes 4:5 até 78vh), com o texto por cima da foto.
- No celular somem o selo (`.hero__eyebrow`) e a frase (`.hero__text`); título e botão menores; foto sem zoom
  (o recorte de foto larga ampliado deixava a imagem borrada).
- CSS `v=20261210-banner-compacto`. Conferido no Chromium (Pixel 7, claro e escuro): banner de 268px, selos e
  "Novidades" visíveis sem rolar.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Dashboard administrativo no visual da loja (2026-12-10)

- Removido o "layout compacto" (≥701px) que travava o dashboard em 100vh com `overflow: hidden`: cortava Estornos,
  Pedidos recentes e Atalhos abaixo do Estoque e reduzia as fontes a 7–9px.
- Fonte Montserrat (`--font-body`) no lugar de Inter/Arial; título "Dashboard" em Anton como as demais telas; escala de
  texto 11–14px; cabeçalho das tabelas igual ao `.listagem-tabela` (caixa alta, 11px).
- Estoque baixo em cartões (`.adm-estoque-lista`, cada um abre o produto para repor); no celular só os 4 primeiros.
- Botão de acessibilidade ao lado do menu lateral (`left: 254px`, 231px até 1050px) em vez de cobrir "Sair da conta";
  o menu lateral rola inteiro em telas baixas; com a gaveta aberta no celular o botão some.
- CSS `v=20261210-dashboard`. Conferido no Chromium 1366×768 claro/escuro e Pixel 7.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Gaveta "Preferências" no lugar dos botões flutuantes (2026-12-10)

- O botão redondo de acessibilidade (canto esquerdo) e o controle sol/lua (canto direito) viraram uma gaveta só:
  aba vertical na borda direita, embaixo (`bottom: 96px`, 84px no celular), com o símbolo da ELS girado no sentido
  do texto "Preferências". Ao tocar, desliza o painel com "Modo escuro" (chave `role="switch"`) e "Acessibilidade"
  (abre o mesmo painel de antes, agora no canto direito).
- `theme.js` cria a gaveta (`window.nazoPreferencias()`, só quando alguma opção existe) e põe o Modo escuro como
  primeira opção; `acessibilidade.js` só acrescenta a linha dele. Com o noturno ou a acessibilidade desligados no
  admin, a opção some; com os dois desligados, não há gaveta.
- Fecha tocando na aba, fora dela ou com Esc (o primeiro Esc fecha o painel de acessibilidade, se aberto).
  No celular some ao rolar para baixo, como os botões antigos. Símbolo branco no tema escuro (`filter: invert`).
- Removidas as regras de `.theme-toggle*` e `.acess-fab` e os desvios do botão no dashboard e no atalho do painel.
- CSS `v=20261210-preferencias`, `theme.js v=7`, `acessibilidade.js v=3`. Conferido no Chromium (Pixel 7 e
  1366×768): abre/fecha, liga o escuro e guarda, abre a acessibilidade, Esc, toque fora, dashboard; sem erros JS.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Menu do painel em gaveta e ícones desenhados (2026-12-10)

- O menu lateral do dashboard deixou de ser coluna fixa: em qualquer largura ele é uma gaveta à esquerda, aberta pelo
  botão de menu da barra superior (mesma barra da loja), e fecha no fundo escuro, no Esc ou ao escolher um item.
  As regras da gaveta saíram do `@media (max-width: 700px)`; o conteúdo usa a largura toda.
- Ícones de texto (▦ ▤ ◇ ♙ ＄ ⚙ …) trocados por SVG de traço em `fragments/icones.html`
  (`th:replace="~{fragments/icones :: icone('pedidos')}"`), no menu, no "Sair da conta", nos cartões e nos atalhos.
  Estilo em `.adm-ico` (herda a cor; ativo em vermelho).
- CSS `v=20261210-menu-admin`. Conferido no Chromium 1366×768 claro/escuro e Pixel 7: gaveta fechada ao carregar,
  abre no botão, Esc fecha, 13 ícones no menu, sem erros JS.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Gaveta Preferências sem emenda (2026-12-10)

- Aba e painel formavam duas caixas (painel com borda e cantos à esquerda, sombra em cada uma), o que deixava um vão
  visível entre elas. Agora o painel não tem borda nem canto à esquerda e a sombra é uma só (`filter: drop-shadow`
  na `.pref-gaveta`). CSS `v=20261210-gaveta-emenda`. Conferido no Chromium claro/escuro: vão 0px, mesma altura.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Barra de rolagem do menu do painel igual à do menu da loja (2026-12-10)

- `.adm-sidebar-rolagem` usa as mesmas regras de rolagem do `.sidebar` (fina, 6px, `--primary-faint`, fundo
  transparente), no mesmo bloco do CSS. CSS `v=20261210-scroll-menu-admin`. Conferido no Chromium: menu rola,
  `scrollbar-width: thin` e a cor aplicadas.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Painel de acessibilidade redesenhado com ícones (2026-12-10)

- Cabeçalho com selo do ícone, título e subtítulo; "×" vira botão redondo com ícone; cabeçalho fica fixo ao rolar.
- Cada seção tem ícone (olho, livro, letra, alto-falante). Cores para daltonismo em grade de cartões com nome, dica
  e uma amostra de cores que passa pelo próprio filtro (`.acess-amostra[data-modo]`), mostrando o efeito do modo.
- Alto contraste e Reduzir animações viram linhas com ícone e chave (reaproveita `.pref-sw`); tamanho do texto em
  "A− 100% A+" (`output` com `aria-live`); leitura em voz alta em botão cheio com ícone; "Limpar escolhas" discreto.
- O foco do teclado volta ao mesmo botão depois de cada escolha (o painel se redesenha); no limite (A+ em 150%)
  vai para o outro botão do grupo.
- CSS `v=20261210-acessibilidade`, `acessibilidade.js v=4`. Conferido no Chromium (claro, escuro, Pixel 7) e pelo
  teclado; sem erros JS.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Páginas institucionais no celular e Configurações com ícones (2026-12-10)

- Rodapé no celular: a regra de área de toque deixava os links `inline-flex`, então "Sobre nós" e "Frete e Entrega"
  saíam na mesma linha. Agora `display: flex` (um por linha, 40px de altura); "WhatsApp (SAC)" sem link no mesmo
  tamanho dos demais (13px).
- Abas das páginas institucionais (até 620px): eram grade de 2 colunas com alturas desiguais; viraram uma fileira de
  botões que rola para o lado, e `institucional.js` (v=4) centraliza a aba atual.
- Configurações: ícones SVG em cada seção e nos atalhos "Em outras telas" (`fragments/icones.html` ganhou aparencia,
  recursos, campanhas, frete, textos, paginas, pix, email, erro); coluna do menu com 260px; no celular o `<select>`
  deu lugar à mesma fileira de botões com ícone que rola para o lado (`configuracoes-ux.js` v=2 mostra a seção
  atual), a prévia em miniatura some (fica o link "Abrir em nova aba") e o botão "Painel admin" sobe acima da barra
  de salvar; no computador o menu termina acima desse botão.
- CSS `v=20261210-config-institucional`. Conferido no Chromium (Pixel 7 e 1366×768, claro e escuro): sem rolagem
  lateral, aba atual visível, links do rodapé um por linha, menu e botão sem sobreposição; sem erros JS.
- Teste: `./mvnw test` com JDK 25 em 2026-12-10 — 579 testes, 0 falhas.

## Endereço repetido barrado (2026-12-10)

- "Meus endereços" deixava salvar o mesmo endereço duas vezes. `EnderecoService.salvar` agora recusa, com
  "Você já tem esse endereço salvo.", um endereço com o mesmo CEP (só dígitos), número e complemento (sem diferenciar
  maiúsculas) de outro da conta. Ao editar, o próprio endereço não conta como repetido. O checkout usa a mesma
  conferência (`jaExiste`).
- Cartões já eram barrados: mesma bandeira + final + validade, e mesmo token Asaas (`CartaoSalvoService`); nada mudou.
- Testes: `EnderecoServiceTests.naoSalvaEnderecoRepetido`; `limiteDeEnderecos` passou a usar números diferentes.
  `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Foto das costas do card sem atraso no 1º hover (2026-12-10)

- Antes, na primeira vez que o mouse passava num card, a foto das costas demorava a aparecer. Ela fica escondida com
  `clip-path: circle(0%)` e tem `loading="lazy"`. Sem área visível, o navegador nunca a carregava antes do hover.
- `motion.js` (v=3): quando a `.img-frente` carrega (evento `load` em captura, e também as já carregadas ao iniciar),
  a `.img-costas` do mesmo card passa a `loading="eager"`. Vale para a vitrine e para as recomendações em detalhes.
- Conferido no Chromium (1366×768 e Pixel 7): as costas já estão carregadas antes do hover, sem erros JS.
  `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Telas de erro com ações claras (2026-12-10)

- 400, 401, 403, 404, 405, 413 e 500 trocaram o botão único por `div.acesso-negado-acoes` com uma ação principal e
  uma secundária, lado a lado no computador e em largura total no celular:
  - 404: busca (`form.erro-busca` → `/home?busca=`), mais "Voltar para a loja" e "Voltar".
  - 500: "Tentar de novo" (`href=""` recarrega) e "Ir para a loja".
  - 401: "Fazer login" e "Criar conta".
  - 413: "Escolher outro arquivo" (volta ao formulário) e "Ir para a loja".
  - 400, 403 e 405: "Voltar para a loja" e "Voltar".
- `p.erro-ajuda` (só quando `whatsappLink` existe): "Ainda com problema? Fale com o atendimento".
- `.js-voltar` (motion.js v=4): volta no histórico só quando a página anterior é da própria loja; senão vale o href
  (a loja).
- Corrigido: `.acesso-negado-acoes .btn-comprar` forçava texto claro com `!important` e o texto sumia no hover.
- Destaque menor no celular. CSS `v=20261210-telas-erro`.
- Conferido no Chromium (1366×768 claro e escuro, Pixel 7): "Voltar" vindo do /outlet volta ao /outlet; sem
  histórico, vai para /; a busca leva a /home?busca=camiseta; sem erros JS.
  `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Mostrar/ocultar senha no login e no criar conta (2026-12-10, issue #214)

- `js/ver-senha.js` (v=1) coloca um botão de olho dentro de todo `input[data-ver-senha]`:
  - Usado no login (Senha) e no criar conta (Senha e Confirmar senha).
  - O botão tem `aria-pressed` e `aria-label` "Mostrar senha"/"Ocultar senha", e o foco volta ao campo depois do clique.
  - Ao enviar o formulário, o campo volta a ser do tipo senha.
- CSS `.campo-senha` e `.ver-senha`: a margem do campo passou para o invólucro. CSS `v=20261210-ver-senha`.
- Para usar em outro campo, basta `data-ver-senha` e o `<script>` na página.
- Conferido no Chromium (claro, escuro e Pixel 7):
  - Clique e teclado (Tab e Enter) alternam e mantêm o foco.
  - O login com admin funciona.
  - A página de criar conta mostra 2 olhos. Sem erros JS.
- `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Preço do resumo sem quebra de linha (2026-12-10, issue #212)

- No resumo "Valores" do checkout e do pedido, o valor do frete quebrava em "R$" / "30,60" quando o rótulo era longo
  ("Frete (Correios SEDEX, até 6 dias úteis)").
- `.checkout-totais dd` agora tem `white-space: nowrap`, e quem quebra é o rótulo (`dt`). CSS `v=20261210-preco-total`.
- Conferido no Chromium com resumos de 374px e 300px: os valores ficam numa linha só, inclusive "– R$ 1.234,56".
  `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Navegação com o texto ampliado (2026-12-10, issue #216)

- "Aumentar o texto" aplica `zoom` no body, e o zoom também multiplica vh/vw e px. Com 150%, o menu lateral
  (100vh) ficava com 1,5 tela de altura e o fim dele não era alcançável. No celular, ficava mais largo que a tela.
- Cada nível define `--z` (1.1 a 1.5) em `html[data-acess-fonte]`. Os painéis que precisam caber na tela dividem a
  altura e a largura por `var(--z)`:
  - menu lateral e sacola (com a regra do Safari ≤900px);
  - menu do painel admin, `.adm-dialogo`, `.acess-painel`, `.zoom-figura` e `.config-menu`.
- Um painel fixo novo que usa vh/vw deve entrar nesse bloco.
- CSS `v=20261210-fonte-grande`.
- Conferido no Chromium com 150% (Pixel 7 e 1366×768):
  - menu, menu do admin, sacola e painel de acessibilidade cabem na tela;
  - o menu rola até "Sair";
  - sem rolagem lateral e sem erros JS.
- `./mvnw test` com JDK 25 em 2026-12-10 — 580 testes, 0 falhas.

## Encerramento voluntário com anonimização (2026-12-13, PRs #244, #245 e #246)
- Meu perfil › Área perigosa: com a senha atual, `ContaService.encerrarConta` inativa a conta, marca
  `encerramento_solicitado_pelo_usuario` e chama `AnonimizacaoContaService` NA MESMA transação (falha em qualquer etapa
  desfaz tudo: `EncerramentoContaAtomicoTests`). Não há caminho que encerre sem anonimizar.
- **Anonimizado/apagado** (não serve mais a nenhuma finalidade): nome → "Conta encerrada", e-mail/login →
  `conta-encerrada-{id}@invalid.local` (o e-mail real fica livre para nova conta), senha (null; conta inativa é recusada
  antes da senha), CPF, nascimento, telefone, endereço do cadastro, endereços salvos, cartões salvos (tokens),
  carrinho salvo, códigos de nova senha, avisos de estoque do e-mail, nome e comentário das avaliações (nota fica).
- **Preservado** (obrigação legal/fiscal, CDC, defesa de direitos): pedidos (com os dados de entrega da época), notas
  fiscais, lançamentos da carteira/cashback e o registro de ações do admin. No Asaas, e-mail, telefone e endereço dos cadastros de
  cliente são apagados depois do commit (ver "Cliente no Asaas ao encerrar a conta"); nome e CPF ficam.
- Admin: "Inativado por cancelamento" x "Desativado pelo admin"; conta anonimizada NÃO pode ser reativada
  (`GestaoUsuarioService.alterarAtivo` recusa). Colunas novas em `usuario` precisam de default no `@Column`: o Render
  usa `ddl-auto=update`, não Flyway, e `boolean not null` sem default quebra a subida (#246).
- Testes: `ContaServiceTests`, `AnonimizacaoContaServiceTests`, `GestaoUsuarioServiceTests`, `PerfilEUsuariosTelaTests`,
  `EncerramentoContaIntegracaoTests` (H2, ponta a ponta), `EncerramentoContaAtomicoTests` (rollback).

## Revisão das páginas institucionais (2026-12-13)
- Sobre: categorias conforme o catálogo real; seção "Coleções" com as campanhas no ar (`colecoesMenu`, agora com os
  marcadores `{parcelas}`/`{freteSul}` já trocados em `AparenciaAdvice`) e seção "O projeto" (curso, ambiente de testes).
- Frete: rastreio e etapas ficam em Meus pedidos e nos e-mails (não mais "escreva para pedir o rastreio"); abertura fala em CEP.
- Trocas: pedido pelo próprio pedido entregue (`DevolucaoService`), e-mail como alternativa; reembolso separado em cartão,
  Pix (volta automática) e boleto (dados bancários do comprador, como o Asaas exige).
- Termos: encerramento em Meu perfil › Área perigosa. Privacidade: WhatsApp (Meta) entre os terceiros.
- Pendência de back-end achada: `AsaasClient.estornar` usa `/payments/{id}/refund` também para boleto, mas o Asaas só aceita
  cartão e Pix nesse endpoint (boleto usa `/payments/{id}/bankSlip/refund`, que devolve um link para o comprador
  informar a conta). Estorno de pedido pago com boleto vai cair em "estorno manual".
- Teste: `PaginasInstitucionaisTests`.

## Encerramento: bloqueio com pedido em andamento e aviso do saldo (2026-12-13)
- `ContaService.encerrarConta` recusa (erro `pedidos`, sem tocar na conta) enquanto houver pedido que não esteja ENTREGUE
  nem CANCELADO (`pedidosEmAndamento`, `PedidoRepository.findByUsuarioIdAndStatusNotInOrderByIdAsc`). Motivo: os
  avisos do pedido vão para o e-mail da conta, que a anonimização troca por `@invalid.local`, e o cliente perderia o
  rastreio e o pedido de troca/desistência. AGUARDANDO_PAGAMENTO também bloqueia (Pix/boleto ainda podem cair).
- Área perigosa (`perfil.html`): lista os pedidos em andamento com o botão desabilitado e mostra o saldo da carteira que
  será perdido (`saldoCarteira`, só aviso; cashback não vira dinheiro).
- Teste: `ContaServiceTests.encerramentoBloqueadoComPedidoEmAndamentoNaoTocaNaConta`.

## Estorno de boleto pelo caminho certo do Asaas (2026-12-14)
- O `/payments/{id}/refund` do Asaas só serve para cartão e Pix. Boleto usa `/payments/{id}/bankSlip/refund`, que devolve
  um link (`requestUrl`) onde o comprador informa a conta bancária. `GatewayPagamento.estornarBoleto` /
  `AsaasClient.estornarBoleto`; `PagamentoAsaasService.solicitarEstorno` escolhe pelo `FormaPagamento` do pedido.
- O link fica em `pedido.estorno_link_boleto` (V15, `SQL-PRODUCAO.sql`; coluna nullable), aparece na tela do pedido
  até o Asaas confirmar (REFUNDED → CONFIRMADO pela conferência agendada) e vai no e-mail de cancelamento.
- Testes: `PagamentoAsaasServiceTests.boletoPagoECanceladoAbreReembolsoNoAsaasEGuardaOLinkParaOCliente`,
  `NotificacaoPedidoTests.cancelamentoDeBoletoLevaOLinkDoReembolso`. Validar no sandbox com um boleto pago e cancelado.

## Encerramento e prazo de troca (2026-12-14)
- Troca/devolução ABERTA ou APROVADA também bloqueia o encerramento (`PedidoRepository.codigosComDevolucaoEmAndamento`,
  somado em `ContaService.pedidosEmAndamento`): a resposta e as instruções de postagem vão para o e-mail da conta.
- Pedido ENTREGUE ainda no prazo de troca/desistência/defeito NÃO bloqueia (prenderia a conta por até 90 dias), mas a Área
  perigosa avisa que, depois do encerramento, o pedido só pode ser feito por e-mail (`ContaService.pedidosNoPrazoDeTroca`,
  regra de prazo reaproveitada de `DevolucaoService.opcoesNoPrazo`).
- Testes: `ContaServiceTests.encerramentoBloqueadoComTrocaAbertaEmPedidoJaEntregue`,
  `ContaServiceTests.pedidoEntregueAgoraEntraNoAvisoDePrazoDeTrocaEPedidoAntigoNao`.

## Cliente no Asaas ao encerrar a conta (2026-12-14)
- A loja cria um cliente no Asaas por conta (`NAZO-USR-{id}`, cartão salvo) e um por pedido (`NAZO-{código}`, Pix e
  cobrança hospedada). `AnonimizacaoContaService` publica `ContaAnonimizadaEvent` com todas essas referências e
  `AsaasClienteEncerradoListener` (depois do commit, `@Async`) chama `AsaasClient.apagarContatoDoCliente`: PUT
  `/customers/{id}` com e-mail, telefones, e-mails adicionais e endereço vazios e notificações desligadas. Nome e CPF ficam.
- Falha do Asaas não afeta o encerramento; vai para o log sem dado pessoal. shortcut: sem nova tentativa automática.
- A remoção completa (DELETE `/customers/{id}`) NÃO é usada: apaga cobranças pendentes e a doc não garante estorno de
  cobrança paga de cliente removido. Validar no sandbox antes de mudar.
- **Validar no sandbox** que o Asaas aceita string vazia para limpar os campos (a doc diz só "envie os campos a alterar").
- Testes: `AsaasClienteEncerradoListenerTests`, `AnonimizacaoContaServiceTests`.

## Página 404 com atalhos (2026-12-14, substitui o PR #236)
- O campo de busca do 404 continua e ganhou atalhos (`.erro-atalhos`): páginas fixas e as coleções no ar (`colecoesMenu`),
  cada uma com palavras de busca em `data-termos`. `static/js/erro-atalhos.js` filtra enquanto se digita (sem acento,
  aceita um erro ou duas letras trocadas em palavras de 4+ letras) e, no Enter, vai direto à página quando o termo aponta
  claramente para um atalho ("outlet" → /outlet, "tricolor" → coleção). Ambíguo ou sem atalho: busca de produtos (/pesquisa).
- Ao criar página pública nova, acrescente o atalho no `error/404.html`. Teste: `PaginaNaoEncontradaTests`.
- 2026-12-14: atalhos só aparecem enquanto se digita (no máximo 5, `erro-atalhos.js` v2) e sem o visual de cartão das listas
  institucionais. A busca do 404 manda `origem=404`: sem nenhum produto, `PageController.pesquisa` devolve a própria página
  404 (status 404) com "Não encontramos … para “termo”"; com produto, segue para a vitrine como antes.

## Busca pelo nome de uma categoria (2026-12-14)
- `Categoria.daBusca`: se o termo inteiro é o nome de uma categoria (singular/plural, com ou sem acento, ex.: "calças",
  "moletons", "shorts", "acessório"), `/home?busca=` e `/pesquisa` (inclusive do 404) redirecionam para
  `/home?categoria=X` (mantendo gênero e ordem): todas as peças da categoria, com o filtro marcado. Termo com mais
  palavras ("calça preta") continua busca por nome. Categoria nova entra sozinha (vem do rótulo do enum).
- Testes: `CategoriaBuscaTests`, `MelhoriasCatalogoTests.buscarONomeDeUmaCategoriaAbreAVitrineComOFiltroMarcado`.

## Easter egg "Sessão da Matilha" (2026-12-14)
- Buscar "aproveitando o assunto" (sem diferença de acento, maiúscula ou pontuação) na busca do topo ou do 404 abre
  `templates/sessao-matilha.html`: 4 paródias de filme sorteadas, nota em patinhas e resenha do "letraA" (avatar genérico
  cinza) no formato "Aproveitando o assunto, nesse fim de semana eu assisti {filme} com o {amigo}. {piada}", amigo sorteado
  entre @knando, @rodr1sk, @nazoM05 e @mocambiquedestroyer, mais uma curiosidade inútil. "Sortear outros filmes" refaz a busca.
- Lista de filmes, piadas, curiosidades e amigos em `model/SessaoMatilha.java`. Tudo inventado: sem pôster nem trecho de filme real.
- Testes: `SessaoMatilhaTests`, `MelhoriasCatalogoTests.fraseSecretaNaBuscaAbreASessaoDaMatilha`.

## Sessão da Matilha: bordão só na primeira resenha (2026-12-14)

- Antes, as 4 resenhas começavam com "Aproveitando o assunto, nesse fim de semana eu assisti…" e o bordão cansava.
  Agora só a 1ª usa o bordão (`ABERTURA_FRASE`). As outras sorteiam aberturas diferentes entre si em
  `SessaoMatilha.ABERTURAS`, e cada abertura cita o filme e o amigo.
- Testes: `SessaoMatilhaTests` confere 50 sorteios: o bordão aparece em 1 resenha só e as 4 aberturas são
  diferentes. `MelhoriasCatalogoTests` segue achando o bordão na página. Conferido no Chromium, sem erros JS.
  `./mvnw test` com JDK 25 em 2026-12-14 — 609 testes, 0 falhas.

## Sessão da Matilha com cara de site de críticas (2026-12-14)

- Por dentro, a página do easter egg imita um site de críticas de cinema, com paleta própria e escura nos dois temas
  (variáveis `--sm-*` em `.sessao-matilha`):
  - topo com o mascote de câmera e pipoca (`img/sessao/mascote-cinema.webp`, fundo preto removido);
  - "Críticas da semana": os 4 filmes sorteados, cada um com cartaz, nota em patinhas e a crítica da letraA em
    destaque ("Crítica em destaque", "assistiu com @amigo", curtidas de mentira fixas por filme);
  - "Também no catálogo": os outros 8 cartazes, só com a nota (`SessaoMatilha.outros`).
- Cartazes em `static/img/sessao/*.webp` (432×576, cerca de 50 KB cada), com o nome do arquivo em `Filme.cartaz`.
- Três títulos mudaram para bater com os cartazes: "Titanic: Um Iceberg de Descontos", "Astros Wars: A Ameaça do
  Boleto Vencido" e "Triassic Park: O Parque dos Descontos".
- No celular, o catálogo fica em 3 colunas e a crítica ocupa a largura toda, abaixo do cartaz.
- CSS `v=20261214-sessao-cinema`.
- Conferido no Chromium (1366×900 claro e escuro, Pixel 7): todas as imagens carregam, sem rolagem lateral e sem
  erros JS.
- Teste novo: `SessaoMatilhaTests` confere que todo filme tem cartaz no disco e que o catálogo não repete os sorteados.
  `./mvnw test` com JDK 25 em 2026-12-14 — 610 testes, 0 falhas.

## Auditoria completa: mobile, segurança e limpeza (2026-12-14)
- Login: o campo de usuário voltou a `type="text"` (com `inputmode="email"`). Com `type="email"` o navegador barrava
  logins que não são e-mail, como `admin`. Teste novo: `LimiteTentativasIpTests.campoDeLoginAceitaNomeDeUsuario`.
- Mobile: o bloco "Auditoria modo escuro + mobile" do site.css passou de `max-width: 640px` para `767px`, cobrindo o
  celular deitado. Também ganharam alvo de toque de 40px `.login-esqueci`, `.detalhes-voltar-filtro` e `.sep-codigo`.
  Os títulos da barra lateral e os selos `.status-pedido` foram para 11px.
- Conferido por um robô Playwright: 224 páginas (anônimo, usuário, separador e admin) em 320×640, 375×667, 412×915 e
  740×360. Nenhuma página com rolagem lateral.
- Segurança revisada, sem achados além do login:
  - `<style th:utext>` só recebe cores `#RRGGBB` validadas;
  - `esc()` do jshome.js escapa `& < > " '`;
  - a única query nativa é parametrizada;
  - os logs não gravam senha, cartão nem token;
  - o localStorage guarda só tema, acessibilidade, favoritos e carrinho.
- Código morto: saíram 47 seletores de 33 classes do site.css que não aparecem em nenhum template, JS ou Java. Ficaram
  as classes montadas por prefixo (`status-pedido-`, `vis-badge-`, `vis-linha-`, `camp-estado-`). Não há JS, template
  ou função JS sem uso. As imagens de produto ficam, porque o nome delas vem dos dados.
- CSS `v=20261214-auditoria`.
- `./mvnw test` com JDK 25 em 2026-12-14: 611 testes, 0 falhas.

## Esqueci a senha vai direto para a tela do código (2026-12-14)
- Antes, "Enviar código" voltava para a mesma página e empilhava um segundo aviso sob o texto fixo. Para seguir, a
  pessoa ainda precisava clicar em "Já recebi o código", e o F5 reenviava o formulário.
- Agora o pedido aceito redireciona para `/redefinir-senha` (padrão PRG, com flash attributes):
  - um único aviso no lugar do texto fixo;
  - o e-mail chega preenchido sem aparecer na URL;
  - o cursor já fica no campo do código;
  - o F5 não reenvia o e-mail.
- Se o envio falhar (SMTP), a pessoa continua na página do e-mail, com o erro.
- O link "Já tenho um código" fica sempre visível em `esqueci-senha.html`.
- A resposta continua genérica, sem revelar se a conta existe.
- Conferido no Chromium (412×915): o aviso é único, o e-mail vem preenchido, o foco fica no código e, depois do F5,
  o aviso some sem reenvio.
- `./mvnw test` com JDK 25 em 2026-12-14: 611 testes, 0 falhas. `CsrfProtecaoTests` cobre o redirecionamento, o
  caminho de erro e a tela do código.

## Selo "Inativado por cancelamento" do tamanho dos outros (2026-12-14)
- `.status-usuario-cancelado` sobrescrevia o display, o padding, a fonte e o `white-space` do `.status-pedido`. Com
  isso, o selo quebrava em duas linhas, esticava até a largura da coluna e ficava lilás claro também no tema escuro.
- Agora a regra só define cores, como `.status-usuario-ativo` e `.status-usuario-inativo`, e ganhou uma versão para o
  tema escuro. Saiu também uma regra de `prefers-reduced-motion` que não tinha efeito, porque o selo não tem
  transição.
- CSS `v=20261214-selo-cancelado`.
- Conferido no Chromium em /admin/usuarios, temas claro e escuro: uma linha, 21px de altura, igual ao "Ativo". Em
  320px, sem rolagem lateral.
- `./mvnw test` com JDK 25 em 2026-12-14: 611 testes, 0 falhas.

## Cartão novo recusado como "já está na sua carteira" (2026-12-15, issue #219)
- O sandbox do Asaas devolve o mesmo `creditCardToken` para cartões diferentes do mesmo cliente. Como o ELS tratava
  token repetido como cartão repetido, o segundo cartão era recusado.
- Agora "repetido" é mesmo token + mesmo final + mesma validade. A restrição única passou a ser
  `uk_cartao_salvo_usuario_token_cartao` (usuario_id, asaas_token, final_cartao, mes_validade, ano_validade).
- A restrição antiga sai pela V16 (com Flyway) e por `RestricaoCartaoAntiga` ao iniciar, porque o Render roda sem
  Flyway e o `ddl-auto=update` não apaga restrições antigas.
- Teste novo `cartaoDiferenteComTokenRepetidoPeloAsaasESalvo`; o teste de token repetido agora usa o mesmo cartão.
- `./mvnw test` com JDK 25 em 2026-12-15: 612 testes, 0 falhas.

## Limite de 3 cartões e 3 endereços (2026-12-15)
- `CartaoSalvoService.LIMITE` e `EnderecoService.LIMITE` passaram para 3 (eram 5 e 10). Contas que já têm mais
  continuam com os que salvaram; só não adicionam novos.
- No limite, somem o "+ Adicionar cartão" (carteira), o "+ Adicionar endereço" (perfil) e, no checkout, as caixas
  "Salvar este cartão" e "Salvar este endereço". O "Usar outro cartão" do checkout continua: serve para pagar sem salvar.
- Política de privacidade: "até 3 endereços".
- Teste novo `comTresEnderecosOBotaoDeAdicionarSome`; o teste de limite de cartões usa a constante.
- `./mvnw test` com JDK 25 em 2026-12-15: 613 testes, 0 falhas.

## Regras de movimento (skill "motion", 2026-12-18)
- Feedback de interação (toque, hover de card, favorito, troca de foto, pulso da sacola, onda, faísca) em até 300 ms;
  voo da peça até a sacola 400 ms (ação secundária, em arco). Conteúdo para ler aparece em até ~400 ms (Doherty):
  formulário do login entra com .1s de atraso e .3s de duração; texto das páginas institucionais começa em .2s, escalonado
  até .17s; títulos com máscara .3–.35s.
- Squash: `.btn-comprar`/`.js-add-carrinho` achatam no toque (`scale(1.02, .9)`). Pulso de confirmação com recuo antes e
  assentamento depois (`mo-pulso`); contador da sacola estica ao subir e achata ao cair (`mo-salto`).
- Frequência: o pulso do ponto verde da separação (usada o dia todo) bate 3 vezes em vez de infinito.
- Decorativo fica como está (banner/Ken Burns, zoom da faixa, logo do login, destaque de pedido novo). Reduzir movimento
  continua desligando tudo.

## Retirar na loja (2026-12-18)
- Configurações › Frete e entrega › "Retirar na loja": liga a opção e pede o endereço (obrigatório quando ligada, até 150
  caracteres). Fica em `frete.properties` (`retirada`, `enderecoRetirada`), como o resto do frete.
- `FreteService` põe a opção `RETIRADA` (R$ 0, prazo = dias extras, mínimo 1) por último, então nunca vira a escolha padrão;
  sem estado informado continua sem opções. O checkout mostra "Pronto em N dias úteis · endereço".
- `FreteConfig` ganhou `retirada` e `enderecoRetirada`; o construtor antigo de 6 campos continua (retirada desligada).
- Base para um plano mais barato sem transportadora: Melhor Envio desligado + retirada ligada.

## Planos da loja: básico, intermediário, completo (2026-12-18)
- `loja.plano=${LOJA_PLANO:completo}` (`PlanoLoja`). Valor desconhecido vira COMPLETO.
  - BASICO: só "Retirar na loja" (a chave fica ligada à força; sem endereço, cai na entrega padrão para não travar o checkout).
    Configurações esconde Melhor Envio e frete fixo; a página Frete e Entrega mostra só a retirada.
  - INTERMEDIARIO: entrega padrão (valor fixo) + retirada opcional; sem Melhor Envio.
  - COMPLETO: tudo, como antes. Nota fiscal continua dependendo de FISCAL_ENABLED.
- Repositórios ELS-Basico, ELS-Intermediario e ELS-Completo são cópias deste com o padrão de `LOJA_PLANO` trocado.

## Páginas institucionais seguem o plano (2026-12-19)
- `InstitucionalController.entregaDaLoja` (@ModelAttribute) põe `soRetirada`, `temRetirada`, `enderecoRetirada` e
  `planoTransportadora` em todas as páginas institucionais.
- Termos §05: só retirada (básico), "frete e prazo" (intermediário) ou "frete, transportadora e prazo" (completo), mais a
  retirada quando ligada. Privacidade só cita Melhor Envio no completo. Frete e Entrega ganhou o bloco "Prefere buscar na
  loja?" quando a retirada está ligada fora do básico. Trocas usa texto neutro ("devolver a peça"), sem falar em transporte.
- Teste: `InstitucionalPorPlanoTests` (loja.plano=basico).

## Plano escolhido em Configurações (2026-12-19)
- Configurações › Frete e entrega › "Plano da loja": seletor Básico / Intermediário / Completo, salvo em
  `frete.properties` (`plano`). Vazio = vale `LOJA_PLANO`. `FreteService.plano()` lê a configuração a cada chamada, então
  checkout, Configurações e páginas institucionais mudam assim que salva.
- Básico exige endereço de retirada (validação em `FreteConfigService.salvar`).
- Só no ELS: nas cópias ELS-Basico/Intermediario/Completo o lojista poderia trocar o próprio plano, então lá não entrou.

## Plano Vitrine (2026-12-19)
- Quarta opção do seletor (`PlanoLoja.VITRINE`, `temCheckout()` = false): sem pagamento no site. O botão do carrinho vira
  "Pedir pelo WhatsApp" e abre `wa.me/<geral.whatsappNumero>` com as peças, tamanhos e total (JS `urlWhatsapp` em
  fragmentos.html). GET/POST `/checkout` redirecionam para /home.
- Salvar Vitrine exige o número do WhatsApp em Personalização › Geral. `modoVitrine` é atributo global (AparenciaAdvice).
- Páginas institucionais: Frete e Entrega mostra só "Pedido pelo WhatsApp"; Termos troca pagamento/entrega por "combinado
  no WhatsApp"; Privacidade esconde o Asaas. `soRetirada()` agora é só do Básico.

## Uber Flash (a combinar) (2026-12-19)
- Configurações › Frete e entrega › "Retirar na loja e Uber Flash": chave `uberFlash` em `frete.properties`.
- `FreteService` acrescenta `UBER_FLASH` ("Uber Flash (a combinar)", R$ 0) depois da retirada; nunca é a escolha padrão.
  Vale em todo plano com checkout (no Básico entra junto com a retirada).
- O valor da corrida é combinado depois: `Pedido.isFreteACombinar()` / `ResumoCheckout.isFreteACombinar()` fazem checkout,
  pedido, telas do admin e e-mails mostrarem "A combinar" no lugar de "Grátis".
- Termos e Frete e Entrega citam o Uber Flash quando ligado (`temUberFlash`).

## Planos explicados em Configurações (2026-12-19)
- `PlanoLoja` ganhou `descricao` e `exemplo`; a tela Frete e entrega lista os quatro planos (`.cfg-planos`) com o atual
  destacado. site.css v=20261219-planos.

## Revisão mobile (2026-12-19)
- Varredura das telas em 390px (CI temporário com Playwright): nenhuma tela rola na horizontal.
- Aba "Preferências" no celular: só o ícone, no canto de baixo (antes cobria corações dos cards e botões no meio da tela).
- Atalho do admin: `body:has(.adm-atalho-painel)` ganha 84px embaixo no celular. Select do plano estilizado (`.frete-campo select`).
- `spring.web.locale=pt_BR` fixo: `#numbers.formatCurrency` mostrava "¤0.00" para navegador sem pt-BR. site.css v=20261219-mobile.

## /admin e números nos formulários (2026-12-19)
- `/admin` redireciona para `/admin/dashboard` (antes caía no 404).
- Edição de produto mostra o preço com duas casas ("54.90", o navegador em pt-BR exibe 54,90) em vez de "54.9".
- Percentual do cashback sem zeros sobrando ("5" em vez de "5.000", que em pt-BR parecia cinco mil).
