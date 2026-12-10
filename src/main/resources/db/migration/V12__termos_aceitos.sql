-- Data em que a pessoa aceitou os Termos e Condições e a Política de Privacidade no cadastro.
alter table usuario add column if not exists termos_aceitos_em timestamp;
