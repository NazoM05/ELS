package com.example.nazomocambique.securityconfig;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/** O data.sql roda em todo startup (dev e render): não pode voltar a criar conta nenhuma com senha conhecida. */
class SemCredenciaisPadraoTests {

	private static final String HASH_ANTIGO = "$2a$10$oz8mJWjsca2yd5hdU5pvzO123repm3JNyZ9fxbFzMs5wVaaccsiZG";

	private static String dataSql() throws IOException {
		return new String(new ClassPathResource("data.sql").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
	}

	@Test
	void dataSqlNaoInsereNemAtualizaContasPorMerge() throws IOException {
		String sql = dataSql().toUpperCase();
		assertFalse(sql.contains("MERGE INTO USUARIO"), "data.sql não deve criar usuários");
		assertFalse(sql.contains("INSERT INTO USUARIO"), "data.sql não deve criar usuários");
	}

	@Test
	void hashDaSenhaDeTesteAntigaSoApareceParaDesativarContasExistentes() throws IOException {
		String sql = dataSql();
		int primeira = sql.indexOf(HASH_ANTIGO);
		assertTrue(primeira >= 0, "a desativação das contas antigas deve continuar no data.sql");
		assertTrue(sql.lastIndexOf(HASH_ANTIGO) == primeira, "o hash só pode aparecer uma vez (no UPDATE de desativação)");
		String trecho = sql.substring(Math.max(0, primeira - 120), primeira).toUpperCase();
		assertTrue(trecho.contains("UPDATE USUARIO SET ATIVO = FALSE"), "o hash antigo só pode ser usado para desativar");
	}
}
