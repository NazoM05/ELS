package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Conteúdo do e-mail de recuperação: traz o código e a validade, usa só o primeiro nome e não deixa HTML entrar. */
class EmailRecuperacaoSenhaTests {

	@Test
	void caminhoFeliz_trazCodigoValidadeEPrimeiroNome() {
		String html = EmailRecuperacaoSenha.html("Maria da Silva", "123456", 15);
		String texto = EmailRecuperacaoSenha.texto("Maria da Silva", "123456", 15);
		for (String corpo : new String[] { html, texto }) {
			assertTrue(corpo.contains("123456"));
			assertTrue(corpo.contains("15 minutos"));
			assertTrue(corpo.contains("Olá, Maria,"));
			assertFalse(corpo.contains("da Silva"));
		}
	}

	@Test
	void nomeVazioOuNuloUsaSaudacaoGenerica() {
		assertTrue(EmailRecuperacaoSenha.texto(null, "000000", 15).startsWith("Olá,\n"));
		assertTrue(EmailRecuperacaoSenha.texto("  ", "000000", 15).startsWith("Olá,\n"));
	}

	@Test
	void nomeComHtmlNaoViraTagNoEmail() {
		String html = EmailRecuperacaoSenha.html("<script>alert(1)</script>", "123456", 15);
		assertFalse(html.contains("<script>"));
	}
}
