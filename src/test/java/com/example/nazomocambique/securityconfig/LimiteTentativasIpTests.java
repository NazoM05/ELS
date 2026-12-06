package com.example.nazomocambique.securityconfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Limite por IP: pedir códigos de recuperação em excesso e errar o token do webhook em excesso dá 429. */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:limite-ip",
		"asaas.webhook-token=token-de-teste-do-webhook-com-mais-de-32-caracteres" })
@AutoConfigureMockMvc
class LimiteTentativasIpTests {

	@Autowired
	MockMvc mvc;

	private int status(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req) throws Exception {
		return mvc.perform(req).andReturn().getResponse().getStatus();
	}

	@Test
	void pedidosDeCodigoPorIpTemLimite() throws Exception {
		int ultimo = 0;
		for (int i = 0; i < 11; i++) {
			ultimo = status(post("/esqueci-senha").param("email", "x" + i + "@exemplo.com").with(csrf()));
		}
		assertEquals(429, ultimo);
	}

	@Test
	void tokenDoWebhookErradoEmExcessoBloqueiaOIp() throws Exception {
		for (int i = 0; i < 20; i++) {
			assertEquals(401, status(post("/webhooks/asaas").header("asaas-access-token", "errado").content("{}")));
		}
		assertEquals(429, status(post("/webhooks/asaas").header("asaas-access-token", "errado").content("{}")));
		// Até o token certo espera: o IP está bloqueado pela janela
		assertEquals(429, status(post("/webhooks/asaas")
				.header("asaas-access-token", "token-de-teste-do-webhook-com-mais-de-32-caracteres").content("{}")));
	}
}
