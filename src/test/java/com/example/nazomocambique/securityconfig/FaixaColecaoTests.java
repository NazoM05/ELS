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
import org.springframework.test.web.servlet.MockMvc;

/** Páginas de coleção abrem com a faixa (foto, nome e frase da campanha). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:faixa-colecao")
@AutoConfigureMockMvc
class FaixaColecaoTests {

	@Autowired
	MockMvc mvc;

	@Test
	void faixaDaColecaoTrocaOsMarcadoresPelosValoresDasConfiguracoes() throws Exception {
		mvc.perform(get("/colecao/tricolor")).andExpect(status().isOk())
				.andExpect(content().string(containsString("sem juros")))
				.andExpect(content().string(not(containsString("{parcelas}"))))
				.andExpect(content().string(not(containsString("{freteSul}"))));
	}

	@Test
	void colecoesFixasMostramAFaixa() throws Exception {
		mvc.perform(get("/colecao/urban-culture")).andExpect(status().isOk())
				.andExpect(content().string(containsString("class=\"faixa-colecao")))
				.andExpect(content().string(containsString("oversized")))
				.andExpect(content().string(containsString("/img/faixa-urban-culture.jpg")))
				.andExpect(content().string(containsString("Moletom Streets Are Our Park Mescla")))
				.andExpect(content().string(containsString("Corta-Vento Anorak Urban Culture Preto")))
				.andExpect(content().string(containsString("Boné Dad Hat NZ Off-White")))
				.andExpect(content().string(containsString("Moletom A Rua É Nossa Bordô")))
				.andExpect(content().string(containsString("Calça Cargo A Rua É Nossa Caqui")))
				.andExpect(content().string(containsString("Corta-Vento Nazo Blueprint Verde Floresta")))
				.andExpect(content().string(containsString("Calça Jogger Cargo Tática Nazo Grafite")));
		mvc.perform(get("/sobre")).andExpect(status().isOk())
				.andExpect(content().string(containsString("href=\"/colecao/urban-culture\"")));
		mvc.perform(get("/colecao/vice-city")).andExpect(status().isOk())
				.andExpect(content().string(containsString("class=\"faixa-colecao")));
		mvc.perform(get("/colecao/tricolor")).andExpect(status().isOk())
				.andExpect(content().string(containsString("class=\"faixa-colecao")));
	}
}
