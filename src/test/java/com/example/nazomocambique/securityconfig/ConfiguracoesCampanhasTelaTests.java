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

/** Telas novas de Configurações (recursos/acessibilidade e campanhas) e o que elas mudam na loja. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:config-campanhas")
@AutoConfigureMockMvc
class ConfiguracoesCampanhasTelaTests {

	@Autowired
	MockMvc mvc;

	@Test
	void adminAbreRecursosEAcessibilidade() throws Exception {
		mvc.perform(get("/admin/configuracoes").param("secao", "recursos").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Modo noturno")))
				.andExpect(content().string(containsString("Audiodescrição")))
				.andExpect(content().string(containsString("Protanopia")));
	}

	@Test
	void adminAbreCampanhasComGuiaDeTamanhoEAsOriginais() throws Exception {
		mvc.perform(get("/admin/configuracoes").param("secao", "campanhas").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("1800 × 600 px")))
				.andExpect(content().string(containsString("Imortal Tricolor")))
				.andExpect(content().string(containsString("/colecao/vice-city")));
	}

	@Test
	void clienteNaoAbreAsConfiguracoes() throws Exception {
		mvc.perform(get("/admin/configuracoes").param("secao", "campanhas").with(user("cliente").roles("USUARIO")))
				.andExpect(status().is3xxRedirection()); // acesso negado leva para /acesso-negado
	}

	@Test
	void homeTrazOCarrosselDasCampanhasEAsOpcoesDeAcessibilidade() throws Exception {
		mvc.perform(get("/home")).andExpect(status().isOk())
				.andExpect(content().string(containsString("data-promo-carrossel")))
				.andExpect(content().string(containsString("promo-camp-a0000001")))
				.andExpect(content().string(containsString("name=\"nazo-recursos\"")));
	}

	@Test
	void colecaoCriadaQueNaoExisteDa404() throws Exception {
		mvc.perform(get("/colecao/nao-existe")).andExpect(status().isNotFound());
	}
}
