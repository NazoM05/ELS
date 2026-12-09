package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Página do erro 500 (templates/error/500.html) com o mascote investigando, sem detalhes técnicos. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pagina-500")
@AutoConfigureMockMvc
class ErroServidorTests {

	@Autowired
	MockMvc mvc;

	@Test
	void erro500MostraAPaginaDaLoja() throws Exception {
		// O MockMvc não faz o desvio interno para /error; aqui simulamos o que o Tomcat faz num 500.
		mvc.perform(get("/error").accept(MediaType.TEXT_HTML)
				.requestAttr("jakarta.servlet.error.status_code", 500)
				.requestAttr("jakarta.servlet.error.request_uri", "/qualquer")
				.requestAttr("jakarta.servlet.error.exception", new IllegalStateException("falha de teste")))
				.andExpect(status().isInternalServerError())
				.andExpect(content().string(containsString("Não sei o que tá acontecendo aqui...")))
				.andExpect(content().string(containsString("/img/mascote-investigando.png")))
				.andExpect(content().string(containsString("mas eu vou descobrir")))
				.andExpect(content().string(not(containsString("Exception"))));
	}
}
