package com.example.nazomocambique.securityconfig;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Visitante: endereço que não existe = 404; endereço que existe e pede login = vai para o login. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:visitante-404")
@AutoConfigureMockMvc
class Visitante404Tests {

	@Autowired
	MockMvc mvc;

	@Test
	void enderecoInexistenteDaNotFoundEmVezDeLogin() throws Exception {
		mvc.perform(get("/pagina-que-nao-existe")).andExpect(status().isNotFound());
		mvc.perform(get("/colecao/x/y/z/nada")).andExpect(status().isNotFound());
	}

	@Test
	void enderecoProtegidoContinuaPedindoLogin() throws Exception {
		mvc.perform(get("/meus-pedidos")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
		mvc.perform(get("/admin/dashboard")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
	}
}
