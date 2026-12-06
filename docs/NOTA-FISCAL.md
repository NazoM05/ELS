# Nota fiscal (NF-e) — Nazo Moçambique

Emissão de **NF-e (nota fiscal de produto, modelo 55)** por um provedor fiscal. O provedor implementado é o
**Focus NFe** (API v2), atrás da interface `EmissorNotaFiscal`: trocar de provedor é escrever outra implementação.

> O Asaas (já usado para Pix) emite apenas nota fiscal de **serviço** (NFS-e) — não serve para venda de roupas.
> Venda de mercadoria exige NF-e, que a SEFAZ do estado do emitente autoriza.

## Status: emissão automática implementada, validação pendente

O pedido agora tenta emitir a NF-e automaticamente após o Asaas confirmar o pagamento e o banco concluir a gravação do status `PAGO`. A rotina só tenta emitir quando a integração fiscal está configurada e os dados fiscais passam pelas validações existentes. A emissão continua idempotente por pedido; notas em andamento/autorizadas não são reenviadas. Se houver rejeição ou indisponibilidade, o pagamento permanece confirmado e a equipe pode corrigir os dados e usar a emissão manual no painel.

Ainda falta rodar `./mvnw test` e executar uma emissão ponta a ponta em **homologação** do Focus NFe.

## Pré-requisitos (fora do código)

- Empresa com **CNPJ**, inscrição estadual e **certificado digital A1** cadastrados no Focus NFe.
- Contador definindo **NCM por categoria**, **CFOP** e **regime/CSOSN**. A loja não adivinha dado tributário:
  sem NCM da categoria a nota não é emitida.

## Modo simulado (projeto de curso, sem CNPJ)

Para demonstrar o fluxo completo sem empresa, certificado nem provedor: `FISCAL_ENABLED=true` e `FISCAL_AMBIENTE=simulado`.
Não precisa de token, CNPJ, UF nem NCM. O que acontece:

- Nenhuma chamada de rede: o `FocusNfeClient` delega ao `EmissorSimulado`, que "autoriza" na hora uma nota **fictícia**
  (série `SIM`, número inventado, chave de 44 dígitos começando em `00`, que nunca existe na SEFAZ).
- A DANFE é uma página da própria loja (`/pedido/{id}/nota-fiscal/simulada`, e `/admin/pedidos/{codigo}/nota-fiscal/simulada`)
  com faixa e marca d'água **"SEM VALOR FISCAL"**, emitente fictício (CNPJ 00.000.000/0000-00) e CPF mascarado.
- O e-mail "Sua nota fiscal" também sai, avisando que a nota é simulada.
- O pedido ainda precisa de CPF válido (a mesma conferência da emissão real).
- **Nunca usar em venda de verdade**: a nota não tem validade nenhuma. Para emitir de verdade, volte a `homologacao`/`producao`.

## Configuração (variáveis de ambiente)

| Variável | Padrão | Função |
|---|---|---|
| `FISCAL_ENABLED` | `false` | liga a emissão |
| `FISCAL_AMBIENTE` | `homologacao` | `producao` só se escrito explicitamente; `simulado` = nota fictícia sem provedor (estudo) |
| `FISCAL_TOKEN` | — | token da empresa no Focus NFe |
| `FISCAL_CNPJ_EMITENTE` / `FISCAL_UF_EMITENTE` | — | CNPJ (14 dígitos) e UF da loja |
| `FISCAL_NCM_PADRAO` | — | NCM de 8 dígitos usado se a categoria não tiver o seu |
| `fiscal.ncm-por-categoria.CAMISETA=…` | — | NCM por categoria (`application.properties`) |
| `FISCAL_CFOP_INTERNO` / `_INTERESTADUAL` | `5102` / `6102` | CFOP dentro/fora do estado |
| `FISCAL_ICMS_CSOSN`, `FISCAL_PIS_CST`, `FISCAL_COFINS_CST`, `FISCAL_ICMS_ORIGEM` | `102`, `99`, `99`, `0` | tributação (Simples Nacional) |

Em homologação o nome do destinatário é trocado pelo texto exigido pelo Focus
(“NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL”) e as notas não têm valor fiscal.

## Fluxo

1. Pedido com pagamento confirmado pelo Asaas → após o commit do pagamento, o sistema tenta emitir a NF-e automaticamente. Se a emissão automática estiver desligada/não configurada ou faltar dado fiscal, o pagamento não é desfeito e o painel administrativo continua permitindo corrigir e emitir manualmente.
2. O sistema confere CPF, endereço, NCM e valores; grava a nota como `PENDENTE` (única por pedido) e envia ao Focus. Chamadas repetidas do webhook não criam uma segunda nota.
3. Fica `PROCESSANDO`; **Atualizar situação** ou a tarefa agendada (2 min) consulta até virar `AUTORIZADA` ou `REJEITADA`.
4. Autorizada: admin abre DANFE/XML; o cliente vê “Abrir DANFE” em `/pedido/{id}`.
5. **Cancelar nota**: só autorizada, justificativa de 15 a 255 caracteres, dentro do prazo da SEFAZ. Não cancela o pedido.

Rejeitada: corrija a causa (mensagem aparece na tela) e use **Emitir de novo** (mesma referência).
Falha de rede ao enviar deixa a nota `PENDENTE`; a sincronização descobre se o provedor recebeu.

## Premissas a confirmar com o contador

Consumidor final pessoa física, não contribuinte de ICMS, venda pela internet, frete por conta do emitente
(modalidade 0, valor rateado entre os itens), Simples Nacional (CSOSN 102), Pix = meio 17, carteira/cashback = meio 05
(crédito da loja), cartão = 03, boleto = 15. A NF-e exige **CPF do destinatário**: pedido de cliente sem CPF é bloqueado.

## Não incluído (próximos passos)

Webhook do Focus (hoje há consulta periódica), carta de correção,
inutilização de numeração, devolução/nota de entrada.

## E-mails ao cliente (2026-12-05)

No e-mail de compra confirmada o cliente recebe a **DANFE simplificada** (emitente, destinatário, itens, totais). Quando a SEFAZ
autoriza a nota, sai outro e-mail "Sua nota fiscal" com número, série, chave de acesso e o link da DANFE oficial (PDF do provedor).
A versão do e-mail é só um resumo e não substitui a DANFE oficial. Sem integração fiscal ligada o bloco vira "Resumo da compra".

## Arquivos

`model/NotaFiscal`, `StatusNotaFiscal` · `repository/NotaFiscalRepository` · `config/FiscalProperties` ·
`service/{EmissorNotaFiscal, FocusNfeClient, NfePayloadBuilder, DadosNota, NotaFiscalService, SincronizacaoNotasFiscaisJob}` ·
`controller/NotaFiscalController` · `templates/admin/pedido/detalhes.html`, `templates/pedido.html` ·
tabela `nota_fiscal` (dev: criada pelo Hibernate; prod: `SQL-PRODUCAO.sql`) · testes `NfePayloadBuilderTests`,
`FocusNfeClientTests`, `NotaFiscalServiceTests`.
