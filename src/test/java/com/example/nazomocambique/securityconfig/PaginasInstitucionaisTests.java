package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.allOf;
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

/** As páginas institucionais descrevem o que a loja faz hoje (sem marcador cru nem processo antigo). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:paginas-institucionais")
@AutoConfigureMockMvc
class PaginasInstitucionaisTests {

	@Autowired
	MockMvc mvc;

	@Test
	void sobreMostraColecoesNoArEOProjeto() throws Exception {
		mvc.perform(get("/sobre")).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("Imortal Tricolor"), containsString("Escola Técnica José César de Mesquita"),
				not(containsString("{parcelas}")), not(containsString("{freteSul}")))));
	}

	@Test
	void trocasEFreteApontamParaMeusPedidos() throws Exception {
		mvc.perform(get("/trocas-e-devolucoes")).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("href=\"/meus-pedidos\""), containsString("volta automaticamente para a conta que fez o Pix"))));
		mvc.perform(get("/frete-e-entrega")).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("href=\"/meus-pedidos\""), not(containsString("Para receber o código de rastreio")))));
	}

	@Test
	void termosEPrivacidadeAtualizados() throws Exception {
		mvc.perform(get("/termos-e-condicoes")).andExpect(content().string(containsString("Meu perfil › Área perigosa")));
		mvc.perform(get("/politica-de-privacidade")).andExpect(content().string(containsString("WhatsApp (atendimento)")));
	}
}
