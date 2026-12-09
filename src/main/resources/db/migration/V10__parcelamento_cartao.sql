-- Parcelamento no cartão: quantas vezes, total cobrado (com juros, quando houver) e o parcelamento no Asaas.
alter table pedido add column if not exists parcelas_cartao integer;
alter table pedido add column if not exists total_cartao numeric(12, 2);
alter table pedido add column if not exists asaas_parcelamento_id varchar(80);
