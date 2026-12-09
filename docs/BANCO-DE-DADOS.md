# Banco de dados — migrações, backup e restauração

## Decisão: Flyway (2026-12-05)

Escolhido por rodar SQL puro e versionado (o time já escreve `sql/*.sql`) e por ter *baseline* para bancos que já existem.
Está **desligado por padrão** (`FLYWAY_ENABLED=false`): desenvolvimento e testes usam H2 com `ddl-auto=update`.

- `db/migration/V1__baseline.sql`: marca o ponto de partida (não executa nada útil em banco existente).
- `db/migration/V2__...sql`: índice de `pedido.asaas_payment_id`.
- Próximas alterações de schema: **novo arquivo `V<n>__descricao.sql`** (nunca editar um já aplicado) e, enquanto o `render`
  ainda usar `ddl-auto=update`, manter a entidade JPA igual.

### Ligar em um banco que já está em produção
1. Faça backup (abaixo).
2. No Render defina `FLYWAY_ENABLED=true`. No primeiro start o Flyway cria `flyway_schema_history`, registra a versão 1 como
   baseline e aplica a V2.
3. Confira os logs ("Successfully applied 1 migration") e a tabela `flyway_schema_history`.

### Banco novo do zero
O repositório ainda **não tem** um `V1` que crie todas as tabelas (só alterações incrementais). Procedimento seguro:
1. Suba o app uma vez com `SPRING_PROFILES_ACTIVE=render` (usa `ddl-auto=update`) apontando para o banco vazio: o Hibernate cria as tabelas.
2. Pare, ligue `FLYWAY_ENABLED=true` e suba de novo (baseline + migrações).
3. Para produção estrita (`prod`, `ddl-auto=validate`), gere o DDL com `pg_dump --schema-only` do banco do passo 1 e guarde em `sql/schema-base.sql`.
   Isso ainda não foi feito: exige um PostgreSQL disponível.

## Backup, retenção e restauração

- **Backup lógico diário** (exemplo): `pg_dump --format=custom --no-owner "$DATABASE_URL" -f els-$(date +%F).dump`
- **Retenção sugerida**: 7 diários + 4 semanais + 3 mensais, em armazenamento fora do Render.
- O Postgres gratuito do Render **expira em 2027-01-03**: antes disso exporte (`pg_dump`) e restaure em um plano pago ou outro provedor.
- **Restauração**: `createdb els_restore && pg_restore --no-owner -d els_restore els-AAAA-MM-DD.dump`.
- **Teste periódico** (mensal): restaurar o último dump em um banco descartável e conferir contagem de `pedido`, `usuario` e `produto`.
- Arquivos enviados pelo admin (`uploads/`) **não** estão no banco: precisam de backup à parte.

## Dados de demonstração × dados reais
`data.sql` e usuários de desenvolvimento só valem nos perfis `dev`/testes; em `prod` `spring.sql.init.mode=never`.
O administrador de produção nasce de `ADMIN_INICIAL_EMAIL`/`ADMIN_INICIAL_SENHA`.
