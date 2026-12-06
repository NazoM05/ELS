-- Trocas e devoluções pedidas pelo cliente (tela do pedido) e respondidas pela equipe.
create table if not exists solicitacao_devolucao (
    id bigserial primary key,
    pedido_id bigint not null references pedido(id),
    tipo varchar(20) not null,
    motivo varchar(500) not null,
    status varchar(20) not null,
    resposta varchar(500),
    criada_em timestamp,
    atualizada_em timestamp
);
create index if not exists idx_solicitacao_devolucao_pedido on solicitacao_devolucao (pedido_id);
