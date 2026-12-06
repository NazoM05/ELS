-- Carrinho guardado na conta (o mesmo carrinho no celular e no computador).
create table if not exists carrinho_salvo (
    usuario_id bigint primary key,
    itens varchar(4000) not null,
    atualizado_em timestamp not null
);
