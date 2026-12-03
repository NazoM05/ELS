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
