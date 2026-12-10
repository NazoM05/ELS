package com.example.nazomocambique.securityconfig;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

/** Visitante: endereço que não existe = 404; endereço que existe e pede login = vai para o login. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:visitante-404")
@AutoConfigureMockMvc
class Visitante404Tests {

	@Autowired
	MockMvc mvc;

	@Autowired
	Environment env;

	/** Página grande com formulário (produto com Avise-me) cortava para o visitante: a sessão do token nascia tarde. */
	@Test
	void visitanteGanhaSessaoAntesDeMontarAPagina() throws Exception {
		var r = mvc.perform(get("/home").accept(org.springframework.http.MediaType.TEXT_HTML)).andReturn();
		org.junit.jupiter.api.Assertions.assertNotNull(r.getRequest().getSession(false));
	}

	/** Sem cookie ainda, o id de sessão ia na URL (";jsessionid=") e o firewall recusava o site.css: página sem estilo. */
	@Test
	void sessaoSoPorCookieSemIdNaUrl() {
		org.junit.jupiter.api.Assertions.assertEquals("cookie", env.getProperty("server.servlet.session.tracking-modes"));
	}

	@Test
	void enderecoInexistenteDaNotFoundEmVezDeLogin() throws Exception {
		mvc.perform(get("/pagina-que-nao-existe")).andExpect(status().isNotFound());
		mvc.perform(get("/colecao/x/y/z/nada")).andExpect(status().isNotFound());
	}

	@Test
	void buscaDaPagina404UsaRotaCanonicaDePesquisa() throws Exception {
		mvc.perform(get("/pagina-que-nao-existe"))
				.andExpect(status().isNotFound())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
					org.hamcrest.Matchers.containsString("action=\"/pesquisa\"")))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
					org.hamcrest.Matchers.containsString("name=\"p\"")));

		mvc.perform(get("/pesquisa").param("p", "camiseta"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/home?busca=camiseta"));
	}

	@Test
	void enderecoProtegidoContinuaPedindoLogin() throws Exception {
		mvc.perform(get("/meus-pedidos")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
		mvc.perform(get("/admin/dashboard")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
	}
}
