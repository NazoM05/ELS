package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Regras da finalização da compra: baixa do estoque por tamanho e bloqueio quando falta estoque. */
@SpringBootTest
class PedidoServiceTests {

	@Autowired
	private PedidoService pedidoService;

	@Autowired
	private ProdutoRepository produtoRepository;

	@Autowired
	private UsuarioRepository usuarioRepository;

	private Long produtoId;
	private Long usuarioId;

	@BeforeEach
	void preparar() {
		Produto p = new Produto();
		p.setNome("Produto teste " + System.nanoTime());
		p.setPreco(60.0f);
		p.setTamanho("P,M,Único");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("P", 1);
		estoque.put("M", 3);
		estoque.put("Único", 2);
		p.setEstoque(estoque);
		produtoId = produtoRepository.save(p).getId();

		Usuario u = new Usuario();
		u.setUsername("cliente" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Teste");
		u.setRole("ROLE_USUARIO");
		usuarioId = usuarioRepository.save(u).getId();
	}

	private DadosEntrega entrega() {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Cliente Teste");
		d.setCpf("529.982.247-25"); // CPF fictício válido: o checkout exige CPF para a cobrança
		d.setTelefone("(51) 99999-9999");
		d.setCep("90000-000");
		d.setEndereco("Rua das Flores");
		d.setNumero("123");
		d.setBairro("Centro");
		d.setCidade("Porto Alegre");
		d.setUf("RS");
		d.setFormaPagamento("PIX");
		return d;
	}

	private Produto recarregar() {
		return produtoRepository.findById(produtoId).orElseThrow();
	}

	@Test
	void quantidade_acima_do_limite_por_item_nao_finaliza_e_nao_altera_o_estoque() {
		CheckoutException e = assertThrows(CheckoutException.class, () -> pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "M", PedidoService.MAX_QUANTIDADE_POR_ITEM + 1))));

		assertTrue(e.getMessage().contains("máximo"));
		assertEquals(3, recarregar().getEstoque().get("M"));
		assertEquals(0, recarregar().getVendidasTotal());
	}

	@Test
	void quantidade_zero_ou_negativa_nao_finaliza_e_nao_devolve_estoque() {
		// Antes, uma quantidade negativa passava na conferência de estoque e aumentava o estoque do tamanho.
		assertThrows(CheckoutException.class, () -> pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "M", -5))));
		assertThrows(CheckoutException.class, () -> pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "M", 0))));

		assertEquals(3, recarregar().getEstoque().get("M"));
		assertEquals(0, recarregar().getVendidasTotal());
	}

	@Test
	void desconta_o_estoque_de_cada_tamanho_vendido() {
		pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "M", 2), new ItemCarrinho(produtoId, "P", 1)));

		Produto p = recarregar();
		assertEquals(1, p.getEstoque().get("M"));
		assertEquals(0, p.getEstoque().get("P"));
		assertEquals(2, p.getEstoque().get("Único"));
		assertEquals(3, p.getVendidasTotal());
	}

	@Test
	void tamanho_em_maiusculas_do_carrinho_baixa_o_tamanho_cadastrado() {
		pedidoService.finalizar(usuarioId, entrega(), List.of(new ItemCarrinho(produtoId, "ÚNICO", 1)));

		assertEquals(1, recarregar().getEstoque().get("Único"));
	}

	@Test
	void sem_estoque_suficiente_nao_finaliza_e_nao_altera_nenhum_tamanho() {
		assertThrows(CheckoutException.class, () -> pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "M", 1), new ItemCarrinho(produtoId, "P", 2))));

		Produto p = recarregar();
		assertEquals(3, p.getEstoque().get("M"));
		assertEquals(1, p.getEstoque().get("P"));
		assertEquals(0, p.getVendidasTotal());
	}

	private DadosEntrega entregaEm(String uf) {
		DadosEntrega d = entrega();
		d.setUf(uf);
		return d;
	}

	@Test
	void tamanho_sem_estoque_nao_vai_para_o_checkout() {
		// P tem 1 unidade: a primeira compra esgota o tamanho; a segunda tentativa (do carrinho velho) é barrada.
		pedidoService.finalizar(usuarioId, entrega(), List.of(new ItemCarrinho(produtoId, "P", 1)));
		assertEquals(0, recarregar().getEstoque().get("P"));

		assertThrows(CheckoutException.class, () -> pedidoService.finalizar(usuarioId, entrega(),
				List.of(new ItemCarrinho(produtoId, "P", 1))));
		assertEquals(0, recarregar().getEstoque().get("P"));
		assertEquals(1, recarregar().getVendidasTotal());
	}

	@Test
	void preco_vem_do_banco_e_sul_tem_frete_gratis_a_partir_de_99() {
		Pedido pedido = pedidoService.finalizar(usuarioId, entregaEm("RS"), List.of(new ItemCarrinho(produtoId, "M", 2)));

		assertEquals(new BigDecimal("120.00"), pedido.getSubtotal());
		assertEquals(0, pedido.getFrete().signum());
		assertEquals(new BigDecimal("120.00"), pedido.getTotal());
	}

	@Test
	void sul_abaixo_de_99_cobra_frete_de_19_90() {
		Pedido pedido = pedidoService.finalizar(usuarioId, entregaEm("SC"), List.of(new ItemCarrinho(produtoId, "M", 1)));

		assertEquals(new BigDecimal("19.90"), pedido.getFrete());
		assertEquals(new BigDecimal("79.90"), pedido.getTotal());
	}

	@Test
	void fora_do_sul_120_reais_ainda_paga_frete() {
		Pedido pedido = pedidoService.finalizar(usuarioId, entregaEm("SP"), List.of(new ItemCarrinho(produtoId, "M", 2)));

		assertEquals(new BigDecimal("19.90"), pedido.getFrete());
		assertEquals(new BigDecimal("139.90"), pedido.getTotal());
	}

	@Test
	void fora_do_sul_frete_gratis_a_partir_de_250() {
		Pedido pedido = pedidoService.finalizar(usuarioId, entregaEm("BA"),
				List.of(new ItemCarrinho(produtoId, "M", 3), new ItemCarrinho(produtoId, "Único", 2)));

		assertEquals(new BigDecimal("300.00"), pedido.getSubtotal());
		assertEquals(0, pedido.getFrete().signum());
	}

	@Test
	void limites_de_frete_gratis_por_regiao() {
		assertEquals(0, PedidoService.calcularFrete(new BigDecimal("99.00"), "PR").signum());
		assertEquals(new BigDecimal("19.90"), PedidoService.calcularFrete(new BigDecimal("249.99"), "RJ"));
		assertEquals(0, PedidoService.calcularFrete(new BigDecimal("250.00"), "RJ").signum());
	}

	// Único por teste: a coluna usuario.cpf é única e o banco dos testes é compartilhado
	private final String CPF_DO_PERFIL = com.example.nazomocambique.CpfDeTeste.novo();
	private static final String CPF_DIGITADO = "85369144087";

	private Usuario comPerfilPreenchido() {
		Usuario u = usuarioRepository.findById(usuarioId).orElseThrow();
		u.setCpf(CPF_DO_PERFIL);
		u.setTelefone("11988887777");
		u.setCep("01001000");
		u.setEndereco("Praça da Sé");
		u.setNumero("1");
		u.setBairro("Sé");
		u.setCidade("São Paulo");
		u.setUf("SP");
		return usuarioRepository.save(u);
	}

	@Test
	void cpf_diferente_no_checkout_nao_sobrescreve_o_cpf_do_perfil() {
		comPerfilPreenchido();
		DadosEntrega d = entrega();
		d.setCpf("853.691.440-87");

		Pedido pedido = pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));

		assertEquals(CPF_DO_PERFIL, usuarioRepository.findById(usuarioId).orElseThrow().getCpf());
		assertEquals(CPF_DIGITADO, pedido.getCpfPagador());
		assertEquals(CPF_DIGITADO, pedido.getCpfParaCobranca());
	}

	@Test
	void checkout_nao_grava_nenhum_dado_no_perfil() {
		comPerfilPreenchido();
		DadosEntrega d = entrega();
		d.setCpf(CPF_DIGITADO);

		pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));

		Usuario u = usuarioRepository.findById(usuarioId).orElseThrow();
		assertEquals("Cliente Teste", u.getNome());
		assertEquals("11988887777", u.getTelefone());
		assertEquals("01001000", u.getCep());
		assertEquals("Praça da Sé", u.getEndereco());
		assertEquals("1", u.getNumero());
		assertEquals("Sé", u.getBairro());
		assertEquals("São Paulo", u.getCidade());
		assertEquals("SP", u.getUf());
	}

	@Test
	void checkout_nao_preenche_um_perfil_vazio() {
		DadosEntrega d = entrega();
		d.setCpf(CPF_DIGITADO);

		Pedido pedido = pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));

		Usuario u = usuarioRepository.findById(usuarioId).orElseThrow();
		assertEquals(null, u.getCpf());
		assertEquals(null, u.getEndereco());
		assertEquals(null, u.getCep());
		assertEquals(null, u.getTelefone());
		// Os dados da compra ficam no pedido
		assertEquals("Rua das Flores", pedido.getEndereco());
		assertEquals(CPF_DIGITADO, pedido.getCpfPagador());
	}

	@Test
	void pedido_antigo_sem_cpf_proprio_usa_o_cpf_do_cadastro() {
		Usuario u = comPerfilPreenchido();
		Pedido antigo = new Pedido();
		antigo.setUsuario(u);

		assertEquals(CPF_DO_PERFIL, antigo.getCpfParaCobranca());
	}
}
