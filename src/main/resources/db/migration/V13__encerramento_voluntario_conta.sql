-- Registra quando e por quem a conta foi inativada, sem apagar o histórico comercial.
alter table usuario add column if not exists data_inativacao timestamp;
alter table usuario add column if not exists encerramento_solicitado_pelo_usuario boolean not null default false;
