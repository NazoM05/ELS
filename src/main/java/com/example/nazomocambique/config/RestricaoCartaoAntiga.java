package com.example.nazomocambique.config;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Remove a restrição antiga (usuario_id, asaas_token) de cartao_salvo. Sem Flyway (Render usa ddl-auto=update), o
 * Hibernate cria a restrição nova mas nunca apaga a antiga, que continuaria barrando um segundo cartão com o mesmo
 * token. Com Flyway ligado, a V16 já fez isso e o comando não muda nada.
 */
@Component
class RestricaoCartaoAntiga implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(RestricaoCartaoAntiga.class);
	private final JdbcTemplate jdbc;

	RestricaoCartaoAntiga(DataSource dataSource) {
		this.jdbc = new JdbcTemplate(dataSource);
	}

	@Override
	public void run(ApplicationArguments args) {
		try {
			jdbc.execute("ALTER TABLE IF EXISTS cartao_salvo DROP CONSTRAINT IF EXISTS uk_cartao_salvo_usuario_token");
		} catch (RuntimeException e) {
			log.warn("Não foi possível remover a restrição antiga de cartao_salvo: {}", e.getMessage());
		}
	}
}
