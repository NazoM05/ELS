-- Token do cartão salvo: único por conta (antes, único na tabela inteira).
alter table if exists cartao_salvo drop constraint if exists ukf2hbpqiprlysaghfqvyv1f401;
alter table if exists cartao_salvo drop constraint if exists cartao_salvo_asaas_token_key;
