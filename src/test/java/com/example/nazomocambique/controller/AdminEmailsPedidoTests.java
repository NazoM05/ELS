package com.example.nazomocambique.controller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.ConfiguracaoEmail;
import com.example.nazomocambique.repository.ConfiguracaoEmailRepository;

/** Chave dos e-mails de pedido em Admin > Pix, Cashback e e-mails: desligada por padrão, só o admin liga. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testes-emails-pedido")
@AutoConfigureMockMvc
@Transactional
class AdminEmailsPedidoTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	ConfiguracaoEmailRepository repo;

	@Test
	void telaMostraOCartaoDesligadoPorPadrao() throws Exception {
		mvc.perform(get("/admin/comercial").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("E-mails de pedido")))
				.andExpect(content().string(containsString("E-mails desligados")));
	}

	@Test
	void adminLigaEDesligaAChave() throws Exception {
		mvc.perform(post("/admin/comercial/emails").with(user("admin").roles("ADMIN")).with(csrf())
				.param("ativo", "true").param("pedidoRecebido", "true").param("pagamentoConfirmado", "true"))
				.andExpect(redirectedUrl("/admin/comercial#emails"));

		ConfiguracaoEmail c = repo.findById(1L).orElseThrow();
		assertTrue(c.isAtivo());
		assertTrue(c.enviaPara(com.example.nazomocambique.model.StatusPedido.PAGO));
		assertFalse(c.isPedidoEnviado(), "caixa não marcada = aviso desligado");

		mvc.perform(post("/admin/comercial/emails").with(user("admin").roles("ADMIN")).with(csrf()))
				.andExpect(redirectedUrl("/admin/comercial#emails"));
		assertFalse(repo.findById(1L).orElseThrow().isAtivo());
	}

	@Test
	void clienteNaoMexeNaChave() throws Exception {
		mvc.perform(post("/admin/comercial/emails").with(user("cliente").roles("USUARIO")).with(csrf()).param("ativo", "true"))
				.andExpect(result -> {
					int codigo = result.getResponse().getStatus();
					assertTrue(codigo == 302 || codigo == 403, "cliente barrado (302 para /acesso-negado ou 403), veio " + codigo);
				});
		assertTrue(repo.findById(1L).isEmpty());
	}
}
