package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Página do erro 404 (templates/error/404.html) com o mascote e a frase da loja. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pagina-404")
@AutoConfigureMockMvc
class PaginaNaoEncontradaTests {

	@Autowired
	MockMvc mvc;

	@Test
	void buscaDo404SemResultadoVoltaParaAPaginaDizendoQueNaoEncontrou() throws Exception {
		mvc.perform(get("/pesquisa").param("p", "<b>qwzxkj</b>").param("origem", "404").accept(MediaType.TEXT_HTML))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Não encontramos nenhuma página nem produto")))
				.andExpect(content().string(containsString("&lt;b&gt;qwzxkj&lt;/b&gt;")))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("<b>qwzxkj</b>"))));
		mvc.perform(get("/pesquisa").param("p", "oversized").param("origem", "404"))
				.andExpect(status().is3xxRedirection())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/home?busca=oversized"));
	}

	@Test
	void erro404TemAtalhosParaAsPaginasDaLoja() throws Exception {
		mvc.perform(get("/error").accept(MediaType.TEXT_HTML)
				.requestAttr("jakarta.servlet.error.status_code", 404)
				.requestAttr("jakarta.servlet.error.request_uri", "/pagina-que-nao-existe"))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("data-erro-atalhos")))
				.andExpect(content().string(containsString("href=\"/outlet\" data-termos=\"promoção")))
				.andExpect(content().string(containsString("href=\"/colecao/tricolor\"")))
				.andExpect(content().string(containsString("/js/erro-atalhos.js")));
	}

	@Test
	void erro404MostraAPaginaDaLoja() throws Exception {
		// O MockMvc não faz o desvio interno para /error; aqui simulamos o que o Tomcat faz num 404.
		mvc.perform(get("/error").accept(MediaType.TEXT_HTML)
				.requestAttr("jakarta.servlet.error.status_code", 404)
				.requestAttr("jakarta.servlet.error.request_uri", "/pagina-que-nao-existe"))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Opa, parece que perdemos o rastro...")))
				.andExpect(content().string(containsString("/img/mascote-perdido.png")))
				.andExpect(content().string(containsString("Voltar para a loja")));
	}
}
