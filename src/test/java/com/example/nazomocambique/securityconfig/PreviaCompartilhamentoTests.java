package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Prévia do link (WhatsApp, Safari...): páginas públicas apontam para a imagem com a logo, com URL absoluta. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:previa-og")
@AutoConfigureMockMvc
class PreviaCompartilhamentoTests {

	@Autowired
	MockMvc mvc;

	@Test
	void homeTemImagemDeCompartilhamentoComLogo() throws Exception {
		mvc.perform(get("/")).andExpect(status().isOk())
				.andExpect(content().string(containsString("<meta property=\"og:image\" content=\"http://localhost/brand/og-image.png?v=1\">")))
				.andExpect(content().string(containsString("twitter:card")));
		mvc.perform(get("/brand/og-image.png")).andExpect(status().isOk());
	}
}
