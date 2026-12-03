-- CPF informado no checkout fica no pedido e deixa de sobrescrever o cadastro do cliente.
-- Executar uma única vez no PostgreSQL de produção antes de publicar a versão (ddl-auto=validate). Pode rodar mais de uma vez.
-- Pedidos antigos ficam com o campo vazio e seguem usando o CPF do cadastro.
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS cpf_pagador VARCHAR(11);
