-- Executar uma única vez no PostgreSQL de produção antes de publicar a versão.
-- A aplicação usa ddl-auto=validate em produção.
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS asaas_invoice_url VARCHAR(500);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS asaas_bank_slip_url VARCHAR(500);
