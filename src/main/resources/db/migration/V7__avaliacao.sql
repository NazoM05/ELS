-- Avaliações de produto (só de quem recebeu; aparecem na loja depois de aprovadas).
create table if not exists avaliacao (
    id bigserial primary key,
    produto_id bigint not null,
    usuario_id bigint not null,
    nome_exibicao varchar(40) not null,
    nota integer not null,
    comentario varchar(600),
    situacao varchar(12) not null,
    criado_em timestamp not null,
    constraint uk_avaliacao_produto_usuario unique (produto_id, usuario_id)
);
create index if not exists idx_avaliacao_produto_situacao on avaliacao (produto_id, situacao);
