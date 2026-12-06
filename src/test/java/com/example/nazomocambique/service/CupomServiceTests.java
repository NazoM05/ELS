package com.example.nazomocambique.service;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.Cupom;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Cupons: chave geral, regras, produtos em promoção fora da conta, limites, relatório e telas. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cupons")
@AutoConfigureMockMvc
class CupomServiceTests {

	private static final AtomicLong SEQ = new AtomicLong(500_000_000L);

	@Autowired
	CupomService cupons;
	@Autowired
	CupomConfigService chave;
	@Autowired
	PedidoService pedidoService;
	@Autowired
	GestaoPedidoService gestao;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	UsuarioRepository usuarioRepository;
	@Autowired
	MockMvc mvc;

	private Long normal;
	private Long outlet;

	private static String cpfFicticio() {
		String base = String.valueOf(SEQ.incrementAndGet());
		int[] d = new int[11];
		for (int i = 0; i < 9; i++) d[i] = base.charAt(i) - '0';
		for (int k = 9; k < 11; k++) {
			int soma = 0;
			for (int i = 0; i < k; i++) soma += d[i] * (k + 1 - i);
			int dv = 11 - (soma % 11);
			d[k] = dv >= 10 ? 0 : dv;
		}
		StringBuilder sb = new StringBuilder();
		for (int x : d) sb.append(x);
		return sb.toString();
	}

	private Long produto(float preco, boolean emOutlet) {
		Produto p = new Produto();
		p.setNome("Peça Cupom " + System.nanoTime());
		p.setPreco(preco);
		p.setTamanho("M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		if (emOutlet) {
			p.setOutlet(true);
			p.setDescontoOutlet(50);
		}
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", 50);
		p.setEstoque(estoque);
		return produtoRepository.save(p).getId();
	}

	private Long cliente() {
		Usuario u = new Usuario();
		u.setUsername("cupom" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Cupom");
		u.setRole("ROLE_USUARIO");
		u.setCpf(cpfFicticio());
		return usuarioRepository.save(u).getId();
	}

	private static DadosEntrega entrega() {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Cliente Cupom");
		d.setCpf("529.982.247-25");
		d.setTelefone("(51) 99999-9999");
		d.setCep("01310-100");
		d.setEndereco("Avenida Paulista");
		d.setNumero("1000");
		d.setBairro("Bela Vista");
		d.setCidade("São Paulo");
		d.setUf("SP");
		d.setFormaPagamento("PIX");
		return d;
	}

	private Cupom criar(String codigo, String tipo, String valor, Integer limite, Integer porCliente) {
		return cupons.salvar(null, codigo, "@parceira", null, tipo, new BigDecimal(valor), null, null, null, limite, porCliente,
				new BigDecimal("10"), true);
	}

	@BeforeEach
	void preparar() throws Exception {
		chave.definir(true);
		normal = produto(100.0f, false);
		outlet = produto(100.0f, true);
	}

	@AfterEach
	void desligar() throws Exception {
		chave.definir(false);
	}

	private static String codigo(String prefixo) {
		return prefixo + (System.nanoTime() % 100000);
	}

	@Test
	void chaveDesligadaRecusaQualquerCupom() throws Exception {
		Cupom c = criar(codigo("OFF"), Cupom.PERCENTUAL, "10", null, null);
		chave.definir(false);
		assertThrows(CupomService.CupomException.class,
				() -> cupons.conferir(c.getCodigo(), 1L, new BigDecimal("100"), new BigDecimal("100")));
	}

	@Test
	void descontoSoNosProdutosSemPromocaoESemFrete() {
		Cupom c = criar(codigo("DEZ"), Cupom.PERCENTUAL, "10", null, null);
		Long u = cliente();
		Pedido p = pedidoService.finalizar(u, entrega(),
				List.of(new ItemCarrinho(normal, "M", 1), new ItemCarrinho(outlet, "M", 1)), false, c.getCodigo().toLowerCase());
		// 100 (normal) + 50 (outlet): o cupom de 10% vale só sobre os 100
		assertEquals(new BigDecimal("10.00"), p.getDescontoCupom());
		assertEquals(c.getCodigo(), p.getCupomCodigo());
		assertEquals(0, p.getTotal().compareTo(p.getSubtotal().add(p.getFrete()).subtract(new BigDecimal("10.00"))));

		CheckoutException soOutlet = assertThrows(CheckoutException.class, () -> pedidoService.finalizar(u, entrega(),
				List.of(new ItemCarrinho(outlet, "M", 1)), false, c.getCodigo()));
		assertTrue(soOutlet.getErrosCampos().get("cupom").contains("já estão com desconto"));
	}

	@Test
	void valorFixoNuncaPassaDoSubtotalElegivel() {
		Cupom c = criar(codigo("FIXO"), Cupom.VALOR, "500", null, null);
		Pedido p = pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
		assertEquals(new BigDecimal("100.00"), p.getDescontoCupom());
	}

	@Test
	void limitesDeUsoECancelamentoDevolveOUso() {
		Cupom c = criar(codigo("LIM"), Cupom.PERCENTUAL, "5", 2, 1);
		Long a = cliente();
		Pedido p1 = pedidoService.finalizar(a, entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
		assertThrows(CheckoutException.class,
				() -> pedidoService.finalizar(a, entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo()),
				"um uso por cliente");
		pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
		assertThrows(CheckoutException.class,
				() -> pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo()),
				"limite total");
		gestao.atualizar(p1.getCodigo(), StatusPedido.CANCELADO, "", "", "Teste");
		pedidoService.finalizar(a, entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
	}

	@Test
	void desativadoNaoValeERelatorioContaUsosVendasEComissao() {
		Cupom c = criar(codigo("REL"), Cupom.PERCENTUAL, "10", null, null);
		Pedido pago = pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
		gestao.atualizar(pago.getCodigo(), StatusPedido.PAGO, "", "", "Teste");
		Pedido cancelado = pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());
		gestao.atualizar(cancelado.getCodigo(), StatusPedido.CANCELADO, "", "", "Teste");
		pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo());

		CupomService.Resumo r = cupons.relatorio(null, null).stream().filter(x -> x.cupom().getId().equals(c.getId())).findFirst().orElseThrow();
		assertEquals(2, r.usos());
		assertEquals(1, r.pagos());
		assertEquals(1, r.cancelados());
		assertEquals(0, r.vendas().compareTo(pago.getTotal()));
		assertEquals(0, r.comissao().compareTo(pago.getTotal().multiply(new BigDecimal("0.10")).setScale(2, java.math.RoundingMode.HALF_UP)));

		cupons.alternarAtivo(c.getId());
		assertThrows(CheckoutException.class,
				() -> pedidoService.finalizar(cliente(), entrega(), List.of(new ItemCarrinho(normal, "M", 1)), false, c.getCodigo()));
	}

	@Test
	void cadastroRecusaDadosInvalidos() {
		assertThrows(CupomService.CupomException.class, () -> criar("ab", Cupom.PERCENTUAL, "10", null, null));
		assertThrows(CupomService.CupomException.class, () -> criar(codigo("PCT"), Cupom.PERCENTUAL, "95", null, null));
		String dup = codigo("DUP");
		criar(dup, Cupom.PERCENTUAL, "10", null, null);
		assertThrows(CupomService.CupomException.class, () -> criar(dup.toLowerCase(), Cupom.PERCENTUAL, "10", null, null));
	}

	@Test
	void telasDeConfiguracoesDashboardECheckout() throws Exception {
		Cupom c = criar(codigo("TELA"), Cupom.PERCENTUAL, "10", null, null);
		mvc.perform(get("/admin/configuracoes").param("secao", "cupons").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk()).andExpect(content().string(containsString(c.getCodigo())))
				.andExpect(content().string(containsString("Cupons ligados na loja")));
		mvc.perform(get("/admin/dashboard").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Gerenciar cupons")));
		mvc.perform(post("/admin/configuracoes/cupons/chave").with(user("admin").roles("ADMIN")).with(csrf()))
				.andExpect(status().is3xxRedirection());
		mvc.perform(get("/admin/dashboard").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk()).andExpect(content().string(not(containsString("Gerenciar cupons"))));
		mvc.perform(post("/admin/configuracoes/cupons/salvar").with(user("user").roles("USUARIO")).with(csrf())
				.param("codigo", "HACK10").param("valor", "10")).andExpect(status().is3xxRedirection());
		assertTrue(cupons.listar().stream().noneMatch(x -> x.getCodigo().equals("HACK10")), "cliente não cria cupom");
	}
}
