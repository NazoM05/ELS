package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.repository.UsuarioRepository;

/** Termos e Condições, Política de Privacidade e o aceite obrigatório no cadastro. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:termos-privacidade")
@AutoConfigureMockMvc
class TermosEPrivacidadeTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	UsuarioRepository usuarios;

	@Test
	void visitanteAbreAsDuasPaginasELinksAparecemNoRodape() throws Exception {
		mvc.perform(get("/termos-e-condicoes")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Termos e Condições")))
				.andExpect(content().string(containsString("art. 49")))
				.andExpect(content().string(containsString("href=\"/politica-de-privacidade\"")));
		mvc.perform(get("/politica-de-privacidade")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Asaas")))
				.andExpect(content().string(containsString("Melhor Envio")))
				.andExpect(content().string(not(containsString("00.000.000/0001-00"))))
				.andExpect(content().string(containsString("href=\"/termos-e-condicoes\"")));
	}

	@Test
	void cadastroSemAceitarOsTermosNaoCriaConta() throws Exception {
		mvc.perform(post("/criar-conta").with(csrf()).param("nome", "Ana Teste").param("email", "ana.termos@exemplo.com")
				.param("senha", "senha1234").param("confirmarSenha", "senha1234"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("aceite os Termos e Condições")));
		assertTrue(usuarios.findByUsernameIgnoreCase("ana.termos@exemplo.com").isEmpty());
	}

	@Test
	void cadastroComAceiteGuardaADataDoAceite() throws Exception {
		mvc.perform(post("/criar-conta").with(csrf()).param("nome", "Bia Teste").param("email", "bia.termos@exemplo.com")
				.param("senha", "senha1234").param("confirmarSenha", "senha1234").param("aceiteTermos", "true"))
				.andExpect(redirectedUrl("/"));
		assertNotNull(usuarios.findByUsernameIgnoreCase("bia.termos@exemplo.com").orElseThrow().getTermosAceitosEm());
	}
}
