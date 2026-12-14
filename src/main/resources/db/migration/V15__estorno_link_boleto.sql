-- Boleto: link do Asaas onde o comprador informa a conta para receber o reembolso.
alter table pedido add column if not exists estorno_link_boleto varchar(500);
