-- O sandbox do Asaas repete o token para cartões diferentes do mesmo cliente: a unicidade passa a incluir o cartão.
alter table if exists cartao_salvo drop constraint if exists uk_cartao_salvo_usuario_token;
alter table if exists cartao_salvo drop constraint if exists uk_cartao_salvo_usuario_token_cartao;
alter table if exists cartao_salvo add constraint uk_cartao_salvo_usuario_token_cartao
    unique (usuario_id, asaas_token, final_cartao, mes_validade, ano_validade);
