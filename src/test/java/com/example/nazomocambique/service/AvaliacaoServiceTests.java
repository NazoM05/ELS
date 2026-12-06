package com.example.nazomocambique.service;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.CpfDeTeste;
import com.example.nazomocambique.model.Avaliacao;
import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Avaliações: só quem recebeu avalia, uma vez; só aprovadas aparecem; a média da loja é a real. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:avaliacoes")
@AutoConfigureMockMvc
class AvaliacaoServiceTests {

	@Autowired
	MockMvc mvc;
	@Autowired
	AvaliacaoService avaliacoes;
	@Autowired
	AvaliacaoRepository repositorio;
	@Autowired
	PedidoService pedidoService;
	@Autowired
	GestaoPedidoService gestao;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	UsuarioRepository usuarioRepository;

	private record Cenario(Produto produto, Usuario cliente, Pedido pedido) {
	}

	private Cenario cenario() {
		Produto p = new Produto();
		p.setNome("Camiseta Avaliação " + System.nanoTime());
		p.setPreco(60.0f);
		p.setTamanho("M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", 5);
		p.setEstoque(estoque);
		p = produtoRepository.save(p);
		Usuario u = new Usuario();
		u.setUsername("aval" + System.nanoTime() + "@teste.com");
		u.setNome("Marina Souza Lima");
		u.setRole("ROLE_USUARIO");
		u.setCpf(CpfDeTeste.novo());
		u = usuarioRepository.save(u);
		DadosEntrega d = new DadosEntrega();
		d.setNome("Marina Souza Lima");
		d.setCpf(CpfDeTeste.comMascara(u.getCpf()));
		d.setTelefone("(51) 99999-9999");
		d.setCep("01310-100");
		d.setEndereco("Avenida Paulista");
		d.setNumero("1000");
		d.setBairro("Bela Vista");
		d.setCidade("São Paulo");
		d.setUf("SP");
		d.setFormaPagamento("PIX");
		Pedido pedido = pedidoService.finalizar(u.getId(), d, List.of(new ItemCarrinho(p.getId(), "M", 1)));
		return new Cenario(p, u, pedido);
	}

	@Test
	void soQuemRecebeuAvaliaEUmaVezSo() {
		Cenario c = cenario();
		assertFalse(avaliacoes.doCliente(c.produto().getId(), c.cliente()).podeAvaliar(), "pedido ainda não entregue");
		assertThrows(IllegalArgumentException.class, () -> avaliacoes.avaliar(c.produto().getId(), c.cliente(), 5, "Ótima"));

		gestao.atualizar(c.pedido().getCodigo(), StatusPedido.PAGO, "", "", "Teste");
		gestao.atualizar(c.pedido().getCodigo(), StatusPedido.ENTREGUE, "", "", "Teste");
		assertTrue(avaliacoes.doCliente(c.produto().getId(), c.cliente()).podeAvaliar());
		assertThrows(IllegalArgumentException.class, () -> avaliacoes.avaliar(c.produto().getId(), c.cliente(), 6, ""));

		avaliacoes.avaliar(c.produto().getId(), c.cliente(), 4, "  Veste bem, tecido grosso.  ");
		assertThrows(IllegalArgumentException.class, () -> avaliacoes.avaliar(c.produto().getId(), c.cliente(), 5, "de novo"));
		assertEquals(0, avaliacoes.resumo(c.produto().getId()).total(), "pendente não conta");

		Avaliacao a = repositorio.findByProdutoIdAndUsuarioId(c.produto().getId(), c.cliente().getId()).orElseThrow();
		assertEquals("Marina", a.getNomeExibicao(), "só o primeiro nome aparece");
		assertEquals("Veste bem, tecido grosso.", a.getComentario());
		avaliacoes.moderar(a.getId(), true);
		var r = avaliacoes.resumo(c.produto().getId());
		assertEquals(1, r.total());
		assertEquals("4.0", r.mediaTexto());
		assertEquals("★★★★☆", r.estrelas());
	}

	@Test
	void paginaMostraAvaliacaoAprovadaEAdminModera() throws Exception {
		Cenario c = cenario();
		gestao.atualizar(c.pedido().getCodigo(), StatusPedido.PAGO, "", "", "Teste");
		gestao.atualizar(c.pedido().getCodigo(), StatusPedido.ENTREGUE, "", "", "Teste");

		mvc.perform(get("/detalhes/" + c.produto().getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("ainda não tem avaliações")))
				.andExpect(content().string(not(containsString("(120)"))));
		mvc.perform(post("/produto/" + c.produto().getId() + "/avaliar").with(csrf())
				.with(user(c.cliente().getUsername()).roles("USUARIO")).param("nota", "5").param("comentario", "Perfeita!"))
				.andExpect(status().is3xxRedirection());
		Avaliacao a = repositorio.findByProdutoIdAndUsuarioId(c.produto().getId(), c.cliente().getId()).orElseThrow();

		mvc.perform(get("/admin/avaliacoes").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Perfeita!")));
		mvc.perform(post("/admin/avaliacoes/" + a.getId() + "/aprovar").with(csrf()).with(user("admin").roles("ADMIN")))
				.andExpect(status().is3xxRedirection());
		mvc.perform(get("/detalhes/" + c.produto().getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Perfeita!")))
				.andExpect(content().string(containsString("5.0 ★★★★★ (1 avaliação)")));

		mvc.perform(post("/produto/" + c.produto().getId() + "/avaliar").with(csrf()).param("nota", "5"))
				.andExpect(result -> {
					String destino = result.getResponse().getRedirectedUrl();
					if (destino == null || !destino.contains("login")) throw new AssertionError("visitante deve ir ao login");
				});
	}
}
