package com.example.nazomocambique.service;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.CpfDeTeste;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Trilha das ações do painel e carrinho guardado na conta. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:acoes-carrinho")
@AutoConfigureMockMvc
class AcoesECarrinhoContaTests {

	@Autowired
	MockMvc mvc;
	@Autowired
	RegistroAdminService registro;
	@Autowired
	CarrinhoContaService carrinho;
	@Autowired
	UsuarioRepository usuarioRepository;
	@Autowired
	ProdutoRepository produtoRepository;

	@Test
	void postNoPainelViraRegistroSemDadoSensivel() throws Exception {
		mvc.perform(post("/admin/configuracoes/recursos/salvar").with(csrf()).with(user("ana.admin").roles("ADMIN"))
				.param("parcelas", "99").param("senha", "segredo123"))
				.andExpect(status().is3xxRedirection());
		var pagina = registro.buscar("ana.admin", 0);
		assertTrue(pagina.getTotalElements() >= 1);
		var r = pagina.getContent().get(0);
		assertEquals("Mudou recursos e acessibilidade", r.getAcao());
		assertTrue(r.getDetalhe() == null || !r.getDetalhe().contains("segredo"));
		org.junit.jupiter.api.Assertions.assertFalse(r.isSucesso(), "parcelas 99 é recusado: fica como não concluída");

		mvc.perform(get("/admin/acoes").param("busca", "ana.admin").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Mudou recursos e acessibilidade")));
	}

	@Test
	void carrinhoDaContaGuardaSoOEssencialECompletaComOCadastro() throws Exception {
		Usuario u = new Usuario();
		u.setUsername("carrinho" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Carrinho");
		u.setRole("ROLE_USUARIO");
		u.setCpf(CpfDeTeste.novo());
		u = usuarioRepository.save(u);
		Produto p = produtoRepository.findAllByNomeContainingIgnoreCase("Calça Cargo Jeans Nazo Preta").get(0);
		String tam = p.getTamanhosDisponiveis().stream().filter(t -> p.getEstoque().getOrDefault(t, 0) > 2).findFirst().orElseThrow();

		String corpo = "[{\"id\":" + p.getId() + ",\"tamanho\":\"" + tam + "\",\"quantidade\":2,\"preco\":0.01,\"nome\":\"<script>\"},"
				+ "{\"id\":\"abc\",\"tamanho\":\"M\",\"quantidade\":1},{\"id\":999999,\"tamanho\":\"M\",\"quantidade\":1}]";
		mvc.perform(post("/minha-conta/carrinho").with(csrf()).with(user(u.getUsername()).roles("USUARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(corpo))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].nome").value(p.getNome()))
				.andExpect(jsonPath("$[0].preco").value(p.getPrecoComDescontoOutlet()))
				.andExpect(jsonPath("$[0].quantidade").value(2));
		mvc.perform(get("/minha-conta/carrinho").with(user(u.getUsername()).roles("USUARIO")))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].tamanho").value(tam));

		carrinho.limpar(u.getId());
		assertEquals(List.of(), carrinho.obter(u.getId()));
		mvc.perform(get("/minha-conta/carrinho")).andExpect(result -> {
			if (result.getResponse().getStatus() == 200) throw new AssertionError("visitante não tem carrinho na conta");
		});
	}
}
