package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Leitura da mensagem de recusa devolvida pelo Asaas (sem rede). */
class AsaasClientCartaoTests {

	@Test
	void usaADescricaoDoPrimeiroErroDoAsaas() {
		String corpo = "{\"errors\":[{\"code\":\"invalid_creditCard\",\"description\":\"Transação não autorizada. Tente outro cartão.\"}]}";
		assertEquals("Transação não autorizada. Tente outro cartão.", AsaasClient.mensagemRecusa(corpo));
	}

	@Test
	void semCorpoOuComCorpoEstranhoUsaMensagemPadrao() {
		assertTrue(AsaasClient.mensagemRecusa(null).startsWith("O cartão não foi aprovado"));
		assertTrue(AsaasClient.mensagemRecusa("<html>erro</html>").startsWith("O cartão não foi aprovado"));
	}
}
