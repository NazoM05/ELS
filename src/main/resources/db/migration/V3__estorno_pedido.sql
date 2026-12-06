-- Estados do estorno do pedido (SOLICITADO, EM_PROCESSAMENTO, CONFIRMADO, FALHOU), tentativas e próxima tentativa.
alter table pedido add column if not exists estorno_status varchar(20);
alter table pedido add column if not exists estorno_tentativas integer;
alter table pedido add column if not exists estorno_proxima_em timestamp;
