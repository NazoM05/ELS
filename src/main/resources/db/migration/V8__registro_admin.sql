-- Trilha das ações do painel administrativo (quem, quando, o quê).
create table if not exists registro_admin (
    id bigserial primary key,
    quando timestamp not null,
    usuario varchar(150) not null,
    acao varchar(120) not null,
    detalhe varchar(300),
    caminho varchar(200) not null,
    sucesso boolean not null
);
create index if not exists idx_registro_admin_quando on registro_admin (quando);
