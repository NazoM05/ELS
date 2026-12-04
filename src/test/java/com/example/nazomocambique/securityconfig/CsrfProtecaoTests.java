package com.example.nazomocambique.securityconfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Regra: toda operação que altera dados exige token CSRF (inclusive login e logout). Só o webhook do Asaas
 * (servidor para servidor, autenticado por token de cabeçalho) fica de fora.
 */
// Banco próprio: o data.sql roda de novo neste contexto e duplicaria os usuários do banco "nmb"
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:csrf-protecao")
@AutoConfigureMockMvc
class CsrfProtecaoTests {

	@Autowired
	MockMvc mvc;

	private int statusDoPostSemToken(String caminho) throws Exception {
		return mvc.perform(post(caminho)).andReturn().getResponse().getStatus();
	}

	// ------------------------------------------------------------ sem token: tudo recusado

	@Test
	void visitanteSemTokenNaoEnviaFormulariosPublicos() throws Exception {
		List<String> caminhos = List.of("/criar-conta", "/esqueci-senha", "/redefinir-senha", "/perform_login", "/logout");
		for (String caminho : caminhos) {
			assertEquals(403, statusDoPostSemToken(caminho), "POST sem token deveria ser recusado em " + caminho);
		}
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void logadoSemTokenNaoAlteraNada() throws Exception {
		List<String> caminhos = List.of(
				// conta e compra do cliente
				"/perfil/dados", "/perfil/email", "/perfil/senha", "/checkout", "/pedido/1/pix", "/pedido/1/cobranca",
				// painel administrativo
				"/admin/produto/salvar", "/admin/produto/status/1", "/admin/configuracoes/salvar",
				"/admin/configuracoes/restaurar", "/admin/configuracoes/personalizacao/salvar",
				"/admin/configuracoes/personalizacao/restaurar", "/admin/comercial/pix", "/admin/comercial/cashback",
				"/admin/pix", "/admin/cashback", "/admin/pedidos/EL-1/atualizar", "/admin/pedidos/EL-1/nota-fiscal",
				"/admin/pedidos/EL-1/nota-fiscal/atualizar", "/admin/pedidos/EL-1/nota-fiscal/cancelar",
				"/admin/usuarios/1/status", "/admin/separacao/EL-1/status", "/admin/separacao/pedido/EL-1/etiqueta");
		for (String caminho : caminhos) {
			assertEquals(403, statusDoPostSemToken(caminho), "POST sem token deveria ser recusado em " + caminho);
		}
	}

	@Test
	void formularioComTokenVencidoVaiParaUmaPaginaExplicativa() throws Exception {
		// Navegador (Accept: text/html) que enviou o formulário sem token válido
		mvc.perform(post("/esqueci-senha").param("email", "alguem@exemplo.com").accept(MediaType.TEXT_HTML))
				.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/acesso-negado?motivo=csrf"));

		mvc.perform(get("/acesso-negado").param("motivo", "csrf")).andExpect(status().isForbidden())
				.andExpect(view().name("acesso-negado")).andExpect(model().attribute("formularioExpirado", true));
		mvc.perform(get("/acesso-negado")).andExpect(model().attribute("formularioExpirado", false));
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void chamadaDeDadosSemTokenContinuaRecebendoJson() throws Exception {
		mvc.perform(post("/admin/separacao/EL-1/status").param("status", "ENVIADO").accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isForbidden());
	}

	// ------------------------------------------------------------ com token: segue para o controlador

	@Test
	void formulariosPublicosComTokenChegamAoControlador() throws Exception {
		mvc.perform(post("/esqueci-senha").param("email", "ninguem@exemplo.com").with(csrf()))
				.andExpect(status().isOk()).andExpect(view().name("esqueci-senha"));

		mvc.perform(post("/redefinir-senha").param("email", "ninguem@exemplo.com").param("codigo", "000000")
				.param("novaSenha", "Senha1234").param("confirmarSenha", "Senha1234").with(csrf()))
				.andExpect(status().isOk()).andExpect(view().name("redefinir-senha"));
	}

	@Test
	void loginComTokenEhProcessadoEErroDeSenhaVoltaParaOLogin() throws Exception {
		mvc.perform(post("/perform_login").param("username", "ninguem@exemplo.com").param("password", "errada")
				.with(csrf())).andExpect(redirectedUrl("/login?error=true"));
	}

	// ------------------------------------------------------------ logout

	@Test
	@WithMockUser(roles = "USUARIO")
	void sairExigePostComToken() throws Exception {
		mvc.perform(post("/logout").with(csrf())).andExpect(redirectedUrl("/login?logout=true"));
	}

	@Test
	@WithMockUser(roles = "USUARIO")
	void sairPorLinkGetNaoDesloga() throws Exception {
		String redirecionou = mvc.perform(get("/logout")).andReturn().getResponse().getRedirectedUrl();
		assertNotEquals("/login?logout=true", redirecionou);
	}

	@Test
	@WithMockUser(roles = "USUARIO")
	void menuLateralUsaFormularioPostParaSair() throws Exception {
		String html = mvc.perform(get("/home")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();
		assertTrue(html.contains("action=\"/logout\""), "o menu deveria ter um formulário apontando para /logout");
		assertTrue(html.contains("name=\"_csrf\""), "o formulário de sair deveria levar o token CSRF");
		assertFalse(html.contains("href=\"/logout\""), "não pode sobrar link GET para /logout");
	}

	// ------------------------------------------------------------ webhook do Asaas

	@Test
	void webhookDoAsaasNaoPrecisaDeTokenCsrfMasPrecisaDoTokenDoAsaas() throws Exception {
		// 401 vem do controlador (token do Asaas ausente/inválido); 403 seria o CSRF barrando
		mvc.perform(post("/webhooks/asaas").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized());
	}
}
