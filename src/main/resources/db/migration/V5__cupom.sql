-- Cupons de desconto (parcerias) e o cupom usado em cada pedido.
create table if not exists cupom (
    id bigserial primary key,
    codigo varchar(30) not null unique,
    parceiro varchar(80),
    descricao varchar(200),
    tipo varchar(12) not null,
    valor numeric(10,2) not null,
    minimo_pedido numeric(10,2),
    valido_de date,
    valido_ate date,
    limite_usos integer,
    limite_por_cliente integer,
    comissao_percentual numeric(5,2),
    ativo boolean not null default true,
    criado_em timestamp
);
alter table pedido add column if not exists cupom_codigo varchar(30);
alter table pedido add column if not exists desconto_cupom numeric(10,2);
create index if not exists idx_pedido_cupom_codigo on pedido (cupom_codigo);
