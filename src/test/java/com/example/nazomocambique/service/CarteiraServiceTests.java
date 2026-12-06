package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.ConfiguracaoCashback;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ConfiguracaoCashbackRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Carteira de cashback: crédito pela regra configurada pelo admin, uso no checkout (sem gastar mais do que tem),
 * estorno e cancelamento. Cada referência é processada uma única vez (aviso repetido não dá crédito em dobro).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testes-unitarios")
@Transactional
class CarteiraServiceTests {

	@Autowired
	private CarteiraService carteira;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private ConfiguracaoCashbackRepository configuracaoRepository;

	private Long usuarioId;

	@BeforeEach
	void preparar() {
		Usuario u = new Usuario();
		u.setUsername("carteira-" + System.nanoTime() + "@teste.com");
		u.setRole("ROLE_USUARIO");
		u.setAtivo(true);
		usuarioId = usuarioRepository.save(u).getId();
		configurar(true, "5", "50.00", "20.00");
	}

	private void configurar(boolean ativo, String percentual, String minimo, String limite) {
		ConfiguracaoCashback c = configuracaoRepository.findById(1L).orElseGet(ConfiguracaoCashback::new);
		c.setAtivo(ativo);
		c.setPercentual(new BigDecimal(percentual));
		c.setMinimoCompra(new BigDecimal(minimo));
		c.setLimitePorCompra(new BigDecimal(limite));
		configuracaoRepository.save(c);
	}

	private static BigDecimal r(String v) {
		return new BigDecimal(v);
	}

	@Test
	void contaNovaComecaComSaldoZero() {
		assertEquals(r("0.00"), carteira.saldo(usuarioId));
		assertTrue(carteira.historico(usuarioId).isEmpty());
	}

	@Test
	void caminhoFeliz_creditaUsaEMostraNoHistorico() {
		assertEquals(r("10.00"), carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-1"));
		assertEquals(r("10.00"), carteira.saldo(usuarioId));

		carteira.debitar(usuarioId, r("4.00"), "USO-PEDIDO-2");

		assertEquals(r("6.00"), carteira.saldo(usuarioId));
		assertEquals(2, carteira.historico(usuarioId).size());
	}

	@Test
	void avisoDePagamentoRepetidoNaoDaCreditoEmDobro() {
		carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-7");
		assertEquals(BigDecimal.ZERO, carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-7"));
		assertEquals(r("10.00"), carteira.saldo(usuarioId));
	}

	@Test
	void compraAbaixoDoMinimoOuCashbackDesligadoNaoCredita() {
		assertEquals(BigDecimal.ZERO, carteira.creditarCashback(usuarioId, r("49.99"), "CASHBACK-PEDIDO-3"));
		configurar(false, "5", "0", "20.00");
		assertEquals(BigDecimal.ZERO, carteira.creditarCashback(usuarioId, r("500.00"), "CASHBACK-PEDIDO-4"));
		assertEquals(r("0.00"), carteira.saldo(usuarioId));
	}

	@Test
	void creditoRespeitaOLimitePorCompraEArredondaParaBaixo() {
		assertEquals(r("20.00"), carteira.creditarCashback(usuarioId, r("1000.00"), "CASHBACK-PEDIDO-5"), "limite de R$ 20");
		assertEquals(r("3.33"), carteira.creditarCashback(usuarioId, r("66.66"), "CASHBACK-PEDIDO-6"), "5% de 66,66 = 3,333");
	}

	@Test
	void clienteTentaUsarMaisDoQueTem() {
		carteira.creditarCashback(usuarioId, r("100.00"), "CASHBACK-PEDIDO-8");

		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> carteira.debitar(usuarioId, r("5.01"), "USO-PEDIDO-9"));

		assertEquals("Saldo insuficiente na carteira.", e.getMessage());
		assertEquals(r("5.00"), carteira.saldo(usuarioId));
	}

	@Test
	void valorZeroNegativoOuVazioNaoMexeNaCarteira() {
		carteira.creditarCashback(usuarioId, r("100.00"), "CASHBACK-PEDIDO-10");
		carteira.debitar(usuarioId, BigDecimal.ZERO, "USO-A");
		carteira.debitar(usuarioId, r("-3"), "USO-B");
		carteira.debitar(usuarioId, null, "USO-C");
		assertEquals(r("5.00"), carteira.saldo(usuarioId));
	}

	@Test
	void mesmoUsoEnviadoDuasVezesDebitaUmaVezSo() {
		carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-11");
		carteira.debitar(usuarioId, r("3.00"), "USO-PEDIDO-12");
		carteira.debitar(usuarioId, r("3.00"), "USO-PEDIDO-12");
		assertEquals(r("7.00"), carteira.saldo(usuarioId));
	}

	@Test
	void cancelamentoDoPedidoTiraOCashbackGanhoEDevolveOUsado() {
		carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-20"); // +10
		carteira.creditarCashback(usuarioId, r("100.00"), "CASHBACK-PEDIDO-21"); // +5
		carteira.debitar(usuarioId, r("4.00"), "USO-PEDIDO-20"); // 11

		carteira.tratarCancelamentoPedido(usuarioId, 20L, r("4.00"));
		carteira.tratarCancelamentoPedido(usuarioId, 20L, r("4.00")); // repetido: não muda nada

		assertEquals(r("5.00"), carteira.saldo(usuarioId), "11 - 10 (cashback do pedido) + 4 (devolvido)");
	}

	@Test
	void estornoDeCashbackUmaVezSo() {
		carteira.creditarCashback(usuarioId, r("200.00"), "CASHBACK-PEDIDO-30");
		carteira.estornarCashback(usuarioId, r("10.00"), "CASHBACK-PEDIDO-30");
		carteira.estornarCashback(usuarioId, r("10.00"), "CASHBACK-PEDIDO-30");
		assertEquals(r("0.00"), carteira.saldo(usuarioId));
	}

	@Test
	void usuarioInexistente() {
		assertThrows(IllegalArgumentException.class, () -> carteira.saldo(999_999L));
	}
}
