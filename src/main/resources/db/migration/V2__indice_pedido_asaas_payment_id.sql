-- A sincronização de pagamentos consulta pedidos pelo id da cobrança no Asaas. Índice não único (pedidos sem cobrança ficam nulos).
create index if not exists idx_pedido_asaas_payment_id on pedido (asaas_payment_id);
