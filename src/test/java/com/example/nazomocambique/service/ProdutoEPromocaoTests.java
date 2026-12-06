package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.repository.ProdutoRepository;

/**
 * Cadastro de produto pelo admin e desconto da campanha BLACK (unitário): o que o admin pode errar no formulário e o
 * cálculo do preço com desconto.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProdutoEPromocaoTests {

	@Nested
	class FormularioDeProduto {

		@Mock
		private ProdutoRepository produtoRepository;

		private ProdutoService produtos;

		@BeforeEach
		void preparar() {
			produtos = new ProdutoService(produtoRepository);
			when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));
		}

		private Produto form() {
			Produto p = new Produto();
			p.setNome("Camiseta Básica");
			p.setPreco(49.9f);
			p.setCategoria(Categoria.CAMISETA);
			p.setGenero(Genero.UNISSEX);
			p.setTamanho("P,M,G");
			Map<String, Integer> estoque = new HashMap<>();
			estoque.put("P", 3);
			estoque.put("M", -4);
			estoque.put("GG", 10); // tamanho desmarcado no formulário
			p.setEstoque(estoque);
			return p;
		}

		@Test
		void caminhoFeliz_guardaSoOEstoqueDosTamanhosMarcadosESemNegativo() throws Exception {
			Produto salvo = produtos.salvarFormulario(form());

			assertEquals(Map.of("P", 3, "M", 0), salvo.getEstoque());
			assertNull(salvo.getDescontoOutlet());
		}

		@Test
		void semCategoriaOuSemGenero() {
			Produto semCategoria = form();
			semCategoria.setCategoria(null);
			Produto semGenero = form();
			semGenero.setGenero(null);

			assertTrue(assertThrows(IllegalArgumentException.class, () -> produtos.salvarFormulario(semCategoria))
					.getMessage().contains("categoria e o gênero"));
			assertThrows(IllegalArgumentException.class, () -> produtos.salvarFormulario(semGenero));
			verify(produtoRepository, never()).save(any());
		}

		@Test
		void outletComDescontoForaDe1a100() {
			for (Integer desconto : new Integer[] { null, 0, 101, -5 }) {
				Produto p = form();
				p.setOutlet(true);
				p.setDescontoOutlet(desconto);
				assertTrue(assertThrows(IllegalArgumentException.class, () -> produtos.salvarFormulario(p))
						.getMessage().contains("entre 1% e 100%"), "desconto " + desconto);
			}
			verify(produtoRepository, never()).save(any());
		}

		@Test
		void foraDoOutletODescontoEApagado() throws Exception {
			Produto p = form();
			p.setDescontoOutlet(40);

			assertNull(produtos.salvarFormulario(p).getDescontoOutlet());
		}

		@Test
		void precoNegativo() {
			Produto p = form();
			p.setPreco(-1f);
			assertThrows(IllegalArgumentException.class, () -> produtos.salvarFormulario(p));
		}

		@Test
		void edicaoSemImagemNovaMantemAImagemSalva() throws Exception {
			Produto atual = form();
			atual.setId(5L);
			atual.setImagemFrente("frente-antiga.webp");
			atual.setEstoque(new HashMap<>(Map.of("P", 1)));
			when(produtoRepository.findById(5L)).thenReturn(Optional.of(atual));
			Produto edicao = form();
			edicao.setId(5L);
			edicao.setNome("Nome Novo");
			edicao.setImagemFrente("   ");

			Produto salvo = produtos.salvarFormulario(edicao);

			assertSame(atual, salvo);
			assertEquals("Nome Novo", salvo.getNome());
			assertEquals("frente-antiga.webp", salvo.getImagemFrente());
		}

		@Test
		void edicaoDeProdutoQueNaoExisteMais() {
			Produto edicao = form();
			edicao.setId(404L);
			when(produtoRepository.findById(404L)).thenReturn(Optional.empty());

			assertTrue(assertThrows(Exception.class, () -> produtos.salvarFormulario(edicao)).getMessage().contains("não encontrado"));
		}
	}

	@Nested
	class CampanhaBlack {

		private BlackFridayService black(boolean ativo, String percentual) {
			BlackFridayService b = new BlackFridayService();
			ReflectionTestUtils.setField(b, "ativo", ativo);
			ReflectionTestUtils.setField(b, "percentual", new BigDecimal(percentual));
			return b;
		}

		@Test
		void campanhaLigadaAplicaODescontoComDuasCasas() {
			assertEquals(new BigDecimal("69.93"), black(true, "30").aplicar(new BigDecimal("99.90")));
		}

		@Test
		void campanhaDesligadaOuSemDescontoNaoMudaOPreco() {
			BigDecimal preco = new BigDecimal("99.90");
			assertSame(preco, black(false, "30").aplicar(preco));
			assertSame(preco, black(true, "0").aplicar(preco));
			assertNull(black(true, "30").aplicar(null));
		}

		@Test
		void percentualForaDe0a100ERecusadoSemGravarNada() {
			BlackFridayService b = black(false, "0");
			assertThrows(IllegalArgumentException.class, () -> b.salvar(true, new BigDecimal("101")));
			assertThrows(IllegalArgumentException.class, () -> b.salvar(true, new BigDecimal("-1")));
			assertThrows(IllegalArgumentException.class, () -> b.salvar(true, null));
			assertEquals(false, b.isAtivo(), "continua desligada");
		}
	}
}
