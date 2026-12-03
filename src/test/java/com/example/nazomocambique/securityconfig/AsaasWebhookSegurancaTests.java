package com.example.nazomocambique.securityconfig;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Webhook do Asaas: o token do cabeçalho é conferido antes de o corpo ser lido, o tamanho do corpo é limitado e o id
 * da cobrança precisa ter formato de identificador. Nenhum destes casos chega a consultar o Asaas.
 */
// Banco próprio: o data.sql roda de novo neste contexto e duplicaria dados do banco "nmb"
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:webhook-seguranca",
		"asaas.webhook-token=token-de-teste-do-webhook-com-mais-de-32-caracteres" })
@AutoConfigureMockMvc
class AsaasWebhookSegurancaTests {

	private static final String TOKEN = "token-de-teste-do-webhook-com-mais-de-32-caracteres";

	@Autowired
	MockMvc mvc;

	@Test
	void semTokenOuComTokenErradoEhRecusado() throws Exception {
		mvc.perform(post("/webhooks/asaas").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/webhooks/asaas").header("asaas-access-token", "token-errado")
				.contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
	}

	@Test
	void corpoInvalidoSemTokenEhRecusadoPeloTokenEnaoPeloJson() throws Exception {
		// 401 (e não 400) prova que o token é conferido antes de o Spring tentar ler o JSON
		mvc.perform(post("/webhooks/asaas").contentType(MediaType.APPLICATION_JSON).content("{isto não é json"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void corpoMuitoGrandeEhRecusadoMesmoComTokenCerto() throws Exception {
		byte[] grande = new byte[70 * 1024];
		Arrays.fill(grande, (byte) 'a');
		mvc.perform(post("/webhooks/asaas").header("asaas-access-token", TOKEN)
				.contentType(MediaType.APPLICATION_JSON).content(grande)).andExpect(status().is(413));
	}

	@Test
	void idDeCobrancaForaDoFormatoEhRecusadoSemConsultarOAsaas() throws Exception {
		String corpo = "{\"event\":\"PAYMENT_RECEIVED\",\"payment\":{\"id\":\"../customers/x\"}}";
		mvc.perform(post("/webhooks/asaas").header("asaas-access-token", TOKEN)
				.contentType(MediaType.APPLICATION_JSON).content(corpo.getBytes(StandardCharsets.UTF_8)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void eventoQueNaoMudaPedidoEhAceitoEIgnorado() throws Exception {
		String corpo = "{\"event\":\"PAYMENT_CREATED\",\"payment\":{\"id\":\"pay_123\"}}";
		mvc.perform(post("/webhooks/asaas").header("asaas-access-token", TOKEN)
				.contentType(MediaType.APPLICATION_JSON).content(corpo.getBytes(StandardCharsets.UTF_8)))
				.andExpect(status().isOk());
	}
}
