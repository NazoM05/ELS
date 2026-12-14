-- Perfil prod usa ddl-auto=validate: rode antes de subir esta versão.
ALTER TABLE pedido ADD COLUMN servico_frete_codigo VARCHAR(10);
ALTER TABLE pedido ADD COLUMN correios_id_pre_postagem VARCHAR(40);
ALTER TABLE pedido ADD COLUMN correios_codigo_objeto VARCHAR(13);
ALTER TABLE pedido ADD COLUMN etiqueta_gerada_em TIMESTAMP;

-- Cartão e boleto no Asaas (links da fatura hospedada e do PDF do boleto). Pode rodar mais de uma vez.
-- Antes estas duas colunas só estavam em sql/asaas-cartao-boleto-postgresql.sql; quem rodava só este arquivo
-- subia com ddl-auto=validate e o Hibernate recusava o schema.
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS asaas_invoice_url VARCHAR(500);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS asaas_bank_slip_url VARCHAR(500);

-- Limpeza de CPF em producao e manual; script dedicado: sql/limpar-cpfs-postgresql.sql.

-- Nota fiscal (NF-e): uma por pedido. Rode antes de subir a versão com o módulo fiscal.
CREATE TABLE nota_fiscal (
    id BIGSERIAL PRIMARY KEY,
    pedido_id BIGINT NOT NULL UNIQUE REFERENCES pedido (id),
    referencia VARCHAR(40) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    numero VARCHAR(20),
    serie VARCHAR(10),
    chave_acesso VARCHAR(60),
    url_danfe VARCHAR(500),
    url_xml VARCHAR(500),
    mensagem VARCHAR(500),
    justificativa_cancelamento VARCHAR(255),
    criado_em TIMESTAMP,
    atualizado_em TIMESTAMP,
    autorizada_em TIMESTAMP,
    cancelada_em TIMESTAMP
);

-- Credenciais de teste antigas (admin/user/separador com a mesma senha conhecida): o data.sql não as cria mais,
-- mas contas que já existiam em algum banco continuam lá. Rode isto em qualquer banco que tenha rodado o seed antigo
-- (garanta antes que existe OUTRO administrador ativo, senão a loja fica sem acesso ao painel).
UPDATE usuario SET ativo = FALSE
 WHERE senha = '$2a$10$oz8mJWjsca2yd5hdU5pvzO123repm3JNyZ9fxbFzMs5wVaaccsiZG';

-- Recuperação de senha: limites por conta (erros somados entre códigos e códigos enviados por hora).
-- Rode antes de subir a versão com o limite reforçado (perfil prod usa ddl-auto=validate). Pode rodar mais de uma vez.
-- O CREATE só cobre bancos criados antes do módulo de recuperação; onde a tabela já existe, ele não faz nada.
CREATE TABLE IF NOT EXISTS codigo_redefinicao_senha (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL UNIQUE REFERENCES usuario (id),
    codigo_hash VARCHAR(100) NOT NULL,
    criado_em TIMESTAMP NOT NULL,
    expira_em TIMESTAMP NOT NULL,
    tentativas INTEGER NOT NULL,
    utilizado BOOLEAN NOT NULL
);
ALTER TABLE codigo_redefinicao_senha ADD COLUMN IF NOT EXISTS falhas_janela INTEGER NOT NULL DEFAULT 0;
ALTER TABLE codigo_redefinicao_senha ADD COLUMN IF NOT EXISTS janela_falhas_inicio TIMESTAMP;
ALTER TABLE codigo_redefinicao_senha ADD COLUMN IF NOT EXISTS solicitacoes_janela INTEGER NOT NULL DEFAULT 0;
ALTER TABLE codigo_redefinicao_senha ADD COLUMN IF NOT EXISTS janela_solicitacoes_inicio TIMESTAMP;

-- Cartões de crédito salvos na carteira do cliente (token do Asaas; nunca número completo nem CVV).
-- Executar uma única vez no PostgreSQL de produção antes de publicar a versão (ddl-auto=validate). Pode rodar mais de uma vez.
CREATE TABLE IF NOT EXISTS cartao_salvo (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    asaas_token VARCHAR(100) NOT NULL UNIQUE,
    bandeira VARCHAR(30) NOT NULL,
    final_cartao VARCHAR(4) NOT NULL,
    nome_titular VARCHAR(60) NOT NULL,
    mes_validade VARCHAR(2) NOT NULL,
    ano_validade VARCHAR(4) NOT NULL,
    padrao BOOLEAN NOT NULL,
    criado_em TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_cartao_salvo_usuario ON cartao_salvo (usuario_id);

-- Endereços salvos do cliente (vários por conta; etiqueta Casa/Trabalho única por conta; um padrão).
-- Executar antes de publicar a versão no perfil prod (ddl-auto=validate). Pode rodar mais de uma vez.
CREATE TABLE IF NOT EXISTS endereco_usuario (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    tag VARCHAR(20),
    cep VARCHAR(9),
    endereco VARCHAR(150),
    numero VARCHAR(20),
    complemento VARCHAR(60),
    bairro VARCHAR(80),
    cidade VARCHAR(80),
    uf VARCHAR(2),
    padrao BOOLEAN NOT NULL,
    criado_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_endereco_usuario_usuario ON endereco_usuario (usuario_id);
-- Quem já tinha endereço no perfil ganha esse endereço como padrão
INSERT INTO endereco_usuario (usuario_id, tag, cep, endereco, numero, complemento, bairro, cidade, uf, padrao, criado_em)
SELECT u.id, NULL, u.cep, u.endereco, u.numero, u.complemento, u.bairro, u.cidade, u.uf, TRUE, CURRENT_TIMESTAMP
  FROM usuario u
 WHERE (u.cep IS NOT NULL OR u.endereco IS NOT NULL)
   AND NOT EXISTS (SELECT 1 FROM endereco_usuario e WHERE e.usuario_id = u.id);
-- Atenção: pedido.pix_qr_base64 deixou de ser @Lob na entidade e passou a VARCHAR(100000). Se no seu banco de
-- produção a coluna for do tipo "oid", converta com lo_get antes de publicar (não converta com ::text, perde o conteúdo).

-- Chave liga/desliga dos e-mails de pedido (Admin > Pix, Cashback e e-mails). Sem a linha, os e-mails ficam LIGADOS (só saem se o SMTP estiver configurado).
-- Executar antes de publicar a versão no perfil prod (ddl-auto=validate). Pode rodar mais de uma vez.
CREATE TABLE IF NOT EXISTS configuracao_email (
    id BIGINT PRIMARY KEY,
    ativo BOOLEAN NOT NULL,
    pedido_recebido BOOLEAN NOT NULL,
    pagamento_confirmado BOOLEAN NOT NULL,
    pedido_enviado BOOLEAN NOT NULL,
    pedido_entregue BOOLEAN NOT NULL,
    pedido_cancelado BOOLEAN NOT NULL
);

-- 2026-12-05: índice da sincronização de pagamentos (mesmo conteúdo de db/migration/V2). Idempotente.
create index if not exists idx_pedido_asaas_payment_id on pedido (asaas_payment_id);

-- 2026-12-05: estados do estorno (mesmo conteúdo de db/migration/V3). Idempotente.
alter table pedido add column if not exists estorno_status varchar(20);
alter table pedido add column if not exists estorno_tentativas integer;
alter table pedido add column if not exists estorno_proxima_em timestamp;

-- 2026-12-05: trocas e devoluções (mesmo conteúdo de db/migration/V4). Idempotente.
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

-- 2026-12-05: cupons e parcerias (mesmo conteúdo de db/migration/V5). Idempotente.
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

-- 2026-12-06: avise-me quando chegar (mesmo conteúdo de db/migration/V6). Idempotente.
create table if not exists aviso_estoque (
    id bigserial primary key,
    produto_id bigint not null,
    tamanho varchar(20) not null,
    email varchar(150) not null,
    criado_em timestamp not null
);
create index if not exists idx_aviso_estoque_produto on aviso_estoque (produto_id, tamanho);
-- 2026-12-06: avaliações de produto (mesmo conteúdo de db/migration/V7). Idempotente.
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
-- 2026-12-06: trilha das ações do painel (mesmo conteúdo de db/migration/V8). Idempotente.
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

-- 2026-12-06: carrinho na conta (mesmo conteúdo de db/migration/V9). Idempotente.
create table if not exists carrinho_salvo (
    usuario_id bigint primary key,
    itens varchar(4000) not null,
    atualizado_em timestamp not null
);

-- 2026-12-09: aceite dos Termos e da Política de Privacidade no cadastro
alter table usuario add column if not exists termos_aceitos_em timestamp;

-- 2026-12-14: link do reembolso de boleto (Asaas bankSlip/refund)
alter table pedido add column if not exists estorno_link_boleto varchar(500);
