package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Prévia das páginas de erro em /admin/previa-erro/{codigo}: só o admin abre. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:previa-erro")
@AutoConfigureMockMvc
class PreviaErroTests {

	@Autowired
	MockMvc mvc;

	@Test
	void adminVeAsTresPaginas() throws Exception {
		mvc.perform(get("/admin/previa-erro/500").with(user("admin").roles("ADMIN")))
				.andExpect(status().isInternalServerError())
				.andExpect(content().string(containsString("mas eu vou descobrir")));
		mvc.perform(get("/admin/previa-erro/404").with(user("admin").roles("ADMIN")))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Opa, parece que perdemos o rastro...")));
		mvc.perform(get("/admin/previa-erro/403").with(user("admin").roles("ADMIN")))
				.andExpect(status().isForbidden())
				.andExpect(content().string(containsString("Pare aí!")));
		mvc.perform(get("/admin/previa-erro/400").with(user("admin").roles("ADMIN")))
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Eita, esse pedido entalou na porta!")))
				.andExpect(content().string(containsString("/img/mascote-entalado.png")));
		mvc.perform(get("/admin/previa-erro/401").with(user("admin").roles("ADMIN")))
				.andExpect(status().isUnauthorized())
				.andExpect(content().string(containsString("Crachá, por favor!")))
				.andExpect(content().string(containsString("/img/mascote-portaria.png")));
		mvc.perform(get("/admin/previa-erro/405").with(user("admin").roles("ADMIN")))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(content().string(containsString("Por essa porta, não!")))
				.andExpect(content().string(containsString("/img/mascote-porta-errada.png")));
		mvc.perform(get("/admin/previa-erro/413").with(user("admin").roles("ADMIN")))
				.andExpect(status().is(413))
				.andExpect(content().string(containsString("Isso não passa nessa porta!")))
				.andExpect(content().string(containsString("/img/mascote-caixa.png")));
		mvc.perform(get("/admin/previa-erro/999").with(user("admin").roles("ADMIN")))
				.andExpect(status().isNotFound());
	}

	@Test
	void clienteNaoAbreAPrevia() throws Exception {
		mvc.perform(get("/admin/previa-erro/500").with(user("cliente").roles("USUARIO")))
				.andExpect(result -> {
					int s = result.getResponse().getStatus();
					if (s == 500 || s == 200) {
						throw new AssertionError("cliente não deveria ver a prévia (status " + s + ")");
					}
				});
	}
}
