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

/** Página pública Frete e Entrega: o mapa continua com a estimativa por estado e ganha o espaço da média real. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:frete-mapa")
@AutoConfigureMockMvc
class FreteEntregaMapaTests {

	@Autowired
	MockMvc mvc;

	@Test
	void paginaMostraEstimativaPorEstadoESemEntregasReaisNaoInventaMedia() throws Exception {
		mvc.perform(get("/frete-e-entrega"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("2 a 4 dias úteis")))
				.andExpect(content().string(containsString("data-info-real")))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("Média real:"))));
	}
}
