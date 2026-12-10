package com.example.nazomocambique.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * As listas do painel (pedidos, separação, produtos, usuários) usam a barra de filtros da home: busca, menus
 * .filtro-drop com opções de rádio e paginação pelo admin-filtros.js, no lugar das antigas abas.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:filtros-painel")
@AutoConfigureMockMvc
class FiltrosPainelTelaTests {

	@Autowired
	MockMvc mvc;

	private String html(String url) throws Exception {
		return mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	private void temBarra(String html, String... radios) {
		assertTrue(html.contains("filtros-loja filtros-admin"), "barra de filtros");
		assertTrue(html.contains("type=\"search\""), "busca na barra");
		assertTrue(html.contains("admin-filtros.js"), "script dos filtros");
		assertTrue(html.contains("data-resultado") && html.contains("data-limpar"), "contagem e limpar");
		for (String r : radios) {
			assertTrue(html.contains("name=\"" + r + "\""), "menu " + r);
		}
		assertFalse(html.contains("listagem-aba"), "abas antigas");
		assertFalse(html.contains("sep-filtro"), "botões antigos da separação");
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void pedidosTemBuscaEtapaPagamentoEPaginacao() throws Exception {
		String h = html("/admin/pedidos");
		temBarra(h, "etapa", "pagamento");
		assertTrue(h.contains("value=\"aberto\" checked"), "começa em Em aberto");
		assertTrue(h.contains("value=\"PIX\""), "formas de pagamento");
		assertTrue(h.contains("id=\"paginacaoPedidos\""));
		// Enter com o código completo continua abrindo o pedido
		assertTrue(h.contains("action=\"/admin/pedidos/buscar\"") && h.contains("name=\"codigo\""));
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void produtosTemSituacaoCategoriaGeneroEPaginacao() throws Exception {
		String h = html("/admin/produto/listar");
		temBarra(h, "situacao", "categoria", "genero");
		assertTrue(h.contains("value=\"CAMISETA\"") && h.contains("value=\"UNISSEX\""));
		assertTrue(h.contains("id=\"paginacaoProdutos\""));
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void usuariosTemSituacaoPerfilEPaginacao() throws Exception {
		String h = html("/admin/usuarios");
		temBarra(h, "situacao", "perfil");
		assertTrue(h.contains("data-perfil=\""), "linha com o perfil para o filtro");
		assertTrue(h.contains("id=\"paginacaoUsuarios\""));
	}

	@Test
	@WithMockUser(username = "separador", roles = "SEPARADOR")
	void separacaoTemBuscaEEtapa() throws Exception {
		temBarra(html("/admin/separacao"), "etapa");
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void historicoUsaABarraComPeriodoEEtiquetas() throws Exception {
		String h = html("/admin/historico?codigo=EL-1&etapa=PAGO&de=2026-12-01&ate=2026-12-10&soEtapas=true");
		assertTrue(h.contains("filtros-loja filtros-admin") && h.contains("id=\"filtrosHistorico\""));
		assertTrue(h.contains("name=\"etapa\" value=\"PAGO\" checked"), "etapa marcada");
		assertTrue(h.contains("de 01/12 até 10/12"), "período no menu e na etiqueta");
		assertTrue(h.contains("data-limpa=\"codigo\"") && h.contains("data-limpa=\"de ate\"") && h.contains("data-limpa=\"soEtapas\""));
		assertFalse(h.contains("hist-filtros"), "formulário em grade antigo");
	}

	@Test
	@WithMockUser(username = "admin", roles = "ADMIN")
	void acoesUsaABarraDeBuscaEAPaginacaoDaLoja() throws Exception {
		String h = html("/admin/acoes?busca=frete");
		assertTrue(h.contains("filtros-loja filtros-admin") && h.contains("name=\"busca\""));
		assertTrue(h.contains("class=\"filtro-tag\""), "busca ativa vira etiqueta");
		assertFalse(h.contains("acoes-paginas"), "paginação antiga");
	}
}
