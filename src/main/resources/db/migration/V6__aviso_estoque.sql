-- Avise-me quando chegar: e-mail esperando a reposição de um tamanho esgotado (apagado depois do aviso).
create table if not exists aviso_estoque (
    id bigserial primary key,
    produto_id bigint not null,
    tamanho varchar(20) not null,
    email varchar(150) not null,
    criado_em timestamp not null
);
create index if not exists idx_aviso_estoque_produto on aviso_estoque (produto_id, tamanho);
