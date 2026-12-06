package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.ProdutoRepository;

/** Avise-me: cadastro pela página do produto e e-mail quando o admin repõe o tamanho esgotado. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:avise-me")
@AutoConfigureMockMvc
class AvisoEstoqueTests {

	@Autowired
	MockMvc mvc;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	ProdutoService produtoService;
	@Autowired
	AvisoEstoqueService avisoEstoqueService;
	@Autowired
	AvisoEstoqueRepository avisoRepository;
	@MockitoBean
	EnvioEmail envioEmail;

	/** Produto ativo com o tamanho "M" zerado (o seed deixa no máximo um tamanho zerado por produto). */
	private Produto produtoComMEsgotado() throws Exception {
		Produto p = produtoRepository.findAllByNomeContainingIgnoreCase("Moletom Culture From The Streets").get(0);
		Map<String, Integer> estoque = new LinkedHashMap<>(p.getEstoque());
		estoque.put("M", 0);
		p.setEstoque(estoque);
		return produtoService.salvarProduto(p);
	}

	@Test
	void visitantePedeAvisoEReposicaoMandaEmailEApagaOPedido() throws Exception {
		Produto p = produtoComMEsgotado();
		mvc.perform(get("/detalhes/" + p.getId())).andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Avise-me")));
		mvc.perform(post("/produto/" + p.getId() + "/avise-me").with(csrf()).param("tamanho", "M").param("email", "invalido"))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attributeExists("avisoErro"));
		avisoRepository.deleteAll();
		mvc.perform(post("/produto/" + p.getId() + "/avise-me").with(csrf()).param("tamanho", "M").param("email", "Cliente@Exemplo.com"))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attributeExists("avisoOk"));
		assertEquals(1, avisoEstoqueService.pendentes(p.getId()));

		when(envioEmail.configurado()).thenReturn(true);
		Produto form = produtoRepository.findById(p.getId()).orElseThrow();
		Produto edicao = new Produto();
		edicao.setId(form.getId());
		edicao.setNome(form.getNome());
		edicao.setPreco(form.getPreco());
		edicao.setCor(form.getCor());
		edicao.setTipo(form.getTipo());
		edicao.setCategoria(form.getCategoria());
		edicao.setGenero(form.getGenero());
		edicao.setTamanho(form.getTamanho());
		edicao.setStatus(true);
		Map<String, Integer> novo = new LinkedHashMap<>(form.getEstoque());
		novo.put("M", 5);
		edicao.setEstoque(novo);
		produtoService.salvarFormulario(edicao);

		verify(envioEmail, atLeastOnce()).enviar(any(MensagemEmail.class));
		assertEquals(0, avisoEstoqueService.pendentes(p.getId()), "aviso enviado sai da lista");
	}

	@Test
	void recusaEmailInvalidoETamanhoDisponivel() throws Exception {
		Produto p = produtoComMEsgotado();
		assertThrows(IllegalArgumentException.class, () -> avisoEstoqueService.registrar(p.getId(), "M", "sem-arroba"));
		String disponivel = p.getTamanhosDisponiveis().stream().filter(t -> !"M".equals(t)
				&& p.getEstoque().getOrDefault(t, 0) > 0).findFirst().orElseThrow();
		assertThrows(IllegalArgumentException.class, () -> avisoEstoqueService.registrar(p.getId(), disponivel, "a@b.com"));
		assertThrows(IllegalArgumentException.class, () -> avisoEstoqueService.registrar(p.getId(), "XXG3", "a@b.com"));
		String msg = avisoEstoqueService.registrar(p.getId(), "M", "repete@b.com");
		assertTrue(msg.contains("Combinado"));
		assertTrue(avisoEstoqueService.registrar(p.getId(), "M", " REPETE@b.com ").contains("já está na lista"));
		verify(envioEmail, never()).enviar(any());
	}
}
