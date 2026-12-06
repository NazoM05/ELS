package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Regras pequenas dos modelos (unitário): formatação para a tela, leitura dos textos que chegam da URL ou do
 * formulário (com o que a pessoa digita de diferente) e cálculos de estoque e preço.
 */
class ModelosTests {

	@Nested
	class UsuarioFormatacao {

		private Usuario u() {
			Usuario u = new Usuario();
			u.setUsername("maria@exemplo.com");
			u.setCpf("52998224725");
			u.setTelefone("51999991234");
			u.setCep("90010000");
			u.setDataNascimento(LocalDate.of(1990, 5, 20));
			return u;
		}

		@Test
		void caminhoFeliz() {
			Usuario u = u();
			assertEquals("529.982.247-25", u.getCpfFormatado());
			assertEquals("***.982.247-**", u.getCpfMascarado());
			assertEquals("(51) 99999-1234", u.getTelefoneFormatado());
			assertEquals("90010-000", u.getCepFormatado());
			assertEquals("20/05/1990", u.getDataNascimentoFormatada());
		}

		@Test
		void telefoneFixoComOitoDigitos() {
			Usuario u = u();
			u.setTelefone("5133334444");
			assertEquals("(51) 3333-4444", u.getTelefoneFormatado());
		}

		@Test
		void valoresIncompletosSaoMostradosComoEstao() {
			Usuario u = u();
			u.setCpf("123");
			u.setTelefone("9999");
			u.setCep("900");
			assertEquals("123", u.getCpfFormatado());
			assertNull(u.getCpfMascarado(), "CPF incompleto não é mostrado nem mascarado");
			assertEquals("9999", u.getTelefoneFormatado());
			assertEquals("900", u.getCepFormatado());
		}

		@Test
		void semDados() {
			Usuario u = new Usuario();
			assertNull(u.getCpfFormatado());
			assertNull(u.getTelefoneFormatado());
			assertNull(u.getCepFormatado());
			assertNull(u.getDataNascimentoFormatada());
		}

		@Test
		void nomeDeExibicaoCaiParaOEmailQuandoNaoHaNome() {
			Usuario u = u();
			assertEquals("maria@exemplo.com", u.getNomeExibicao());
			u.setNome("   ");
			assertEquals("maria@exemplo.com", u.getNomeExibicao());
			u.setNome("Maria");
			assertEquals("Maria", u.getNomeExibicao());
		}

		@Test
		void rotuloDoPerfil() {
			Usuario u = u();
			u.setRole("ROLE_ADMIN");
			assertEquals("Administrador", u.getRotuloPerfil());
			u.setRole("ROLE_SEPARADOR");
			assertEquals("Separador", u.getRotuloPerfil());
			u.setRole("ROLE_USUARIO");
			assertEquals("Cliente", u.getRotuloPerfil());
			u.setRole(null);
			assertEquals("Cliente", u.getRotuloPerfil());
		}
	}

	@Nested
	class TextosDaTela {

		@Test
		void formaDePagamento() {
			assertEquals(FormaPagamento.PIX, FormaPagamento.deTexto("pix"));
			assertEquals(FormaPagamento.CARTAO, FormaPagamento.deTexto(" Cartao "));
			assertEquals(FormaPagamento.BOLETO, FormaPagamento.deTexto("BOLETO"));
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = { "  ", "dinheiro", "cartão" })
		void formaDePagamentoInvalida(String texto) {
			assertNull(FormaPagamento.deTexto(texto));
		}

		@Test
		void statusDoPedido() {
			assertEquals(StatusPedido.PAGO, StatusPedido.deTexto(" pago "));
			assertNull(StatusPedido.deTexto("qualquer"));
			assertNull(StatusPedido.deTexto(""));
			assertTrue(StatusPedido.AGUARDANDO_PAGAMENTO.isEmAberto());
			assertTrue(StatusPedido.PAGO.isEmAberto());
			assertFalse(StatusPedido.CANCELADO.isEmAberto());
		}

		@Test
		void categoriaEGenero() {
			assertEquals(Categoria.CAMISETA, Categoria.deTexto("camiseta"));
			assertNull(Categoria.deTexto("sapato-que-nao-existe"));
			assertNull(Categoria.deTexto(null));
			assertEquals(Genero.FEMININO, Genero.deTexto("feminino "));
			assertNull(Genero.deTexto("x"));
		}

		@Test
		void ordenacaoDesconhecidaViraPadrao() {
			assertEquals(Ordenacao.NOVIDADES, Ordenacao.deTexto("NOVIDADES"));
			assertEquals(Ordenacao.MENOR_PRECO, Ordenacao.deTexto("menor-preco"));
			assertEquals(Ordenacao.PADRAO, Ordenacao.deTexto("maior-preco"));
			assertEquals(Ordenacao.PADRAO, Ordenacao.deTexto(""));
			assertEquals(Ordenacao.PADRAO, Ordenacao.deTexto(null));
		}
	}

	@Nested
	class ProdutoEstoqueEPreco {

		private Produto produto(String tamanhos, Map<String, Integer> estoque) {
			Produto p = new Produto();
			p.setNome("Camiseta");
			p.setTamanho(tamanhos);
			p.setEstoque(estoque);
			p.setPreco(100f);
			return p;
		}

		@Test
		void tamanhosDaListaIgnoramEspacosEVazios() {
			assertEquals(List.of("P", "M", "G"), produto(" P, M ,,G ", Map.of()).getTamanhosDisponiveis());
			assertEquals(List.of(), produto("", Map.of()).getTamanhosDisponiveis());
			assertEquals(List.of(), produto(null, Map.of()).getTamanhosDisponiveis());
		}

		@Test
		void tamanhoDigitadoDiferenteDoCadastroAindaEEncontrado() {
			Produto p = produto("Único", Map.of("Único", 3));
			assertEquals("Único", p.resolverTamanho("ÚNICO"));
			assertEquals("Único", p.resolverTamanho(" unico "));
			assertNull(p.resolverTamanho("GG"), "tamanho que o produto não tem");
			assertNull(p.resolverTamanho(null));
		}

		@Test
		void estoqueDoTamanho() {
			Map<String, Integer> estoque = new HashMap<>();
			estoque.put("P", 4);
			estoque.put("M", -2);
			Produto p = produto("P,M,G", estoque);
			assertEquals(4, p.estoqueDoTamanho("P"));
			assertEquals(0, p.estoqueDoTamanho("M"), "estoque negativo conta como zero");
			assertEquals(0, p.estoqueDoTamanho("G"), "sem estoque informado");
			assertEquals(0, p.estoqueDoTamanho(null));
		}

		@Test
		void primeiroTamanhoComEstoqueVemSelecionado() {
			assertEquals("M", produto("P,M,G", Map.of("P", 0, "M", 2, "G", 9)).getTamanhoInicial());
			assertNull(produto("P,M", Map.of("P", 0, "M", 0)).getTamanhoInicial(), "esgotado");
		}

		@Test
		void situacaoDoEstoquePorTamanho() {
			Produto p = produto("P,M,G,GG", Map.of("P", 0, "M", Produto.ESTOQUE_BAIXO, "G", 50));
			List<Produto.EstoqueTamanho> linhas = p.getEstoquePorTamanho();
			assertEquals("ESGOTADO", linhas.get(0).getSituacao());
			assertEquals("BAIXO", linhas.get(1).getSituacao());
			assertEquals("OK", linhas.get(2).getSituacao());
			assertEquals("NAO_INFORMADO", linhas.get(3).getSituacao());
			assertTrue(p.isTemAlertaEstoque());
			assertFalse(produto("G", Map.of("G", 50)).isTemAlertaEstoque());
		}

		@Test
		void estoqueTotal() {
			assertEquals(55, produto("P,M,G", Map.of("P", 0, "M", 5, "G", 50)).getEstoqueTotal());
			assertNull(produto("P", Map.of()).getEstoqueTotal());
		}

		@Test
		void precoComDescontoSoNoOutlet() {
			Produto p = produto("M", Map.of());
			p.setDescontoOutlet(30);
			assertEquals(100.0, p.getPrecoComDescontoOutlet(), 0.001, "fora do Outlet o desconto não vale");
			p.setOutlet(true);
			assertEquals(70.0, p.getPrecoComDescontoOutlet(), 0.001);
			p.setDescontoOutlet(null);
			assertEquals(100.0, p.getPrecoComDescontoOutlet(), 0.001);
		}

		@Test
		void galeriaSoComAsImagensInformadas() {
			Produto p = produto("M", Map.of());
			p.setImagemFrente("frente.svg");
			p.setImagemCostas("  ");
			p.setImagemGuiaTamanhos("guia.svg");
			List<Produto.ImagemGaleria> g = p.getGaleria();
			assertEquals(2, g.size());
			assertEquals("frente", g.get(0).getChave());
			assertEquals("guia", g.get(1).getChave());
		}
	}

	@Nested
	class EnderecoExibicao {

		@Test
		void linhasSemComplementoNemBairro() {
			EnderecoUsuario e = new EnderecoUsuario();
			e.setEndereco("Avenida Paulista");
			e.setNumero("1000");
			e.setCidade("São Paulo");
			e.setUf("SP");
			e.setCep("01310100");
			assertEquals("Avenida Paulista, 1000", e.getLinha1());
			assertEquals("São Paulo/SP · CEP 01310-100", e.getLinha2());
			assertNull(e.getRotuloTag());
			e.setTag("TRABALHO");
			assertEquals("Trabalho", e.getRotuloTag());
		}
	}
}
