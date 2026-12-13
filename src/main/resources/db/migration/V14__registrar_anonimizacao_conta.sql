-- Registra a conclusão da anonimização dos dados pessoais dispensáveis.
alter table usuario add column if not exists dados_anonimizados_em timestamp;
