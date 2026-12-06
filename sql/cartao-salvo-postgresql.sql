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
