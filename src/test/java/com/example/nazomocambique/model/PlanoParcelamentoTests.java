package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

class PlanoParcelamentoTests {

	private static final BigDecimal JUROS = new BigDecimal("1.99");

	@Test
	void ate3xSemJurosEDepoisComJurosAte12x() {
		List<PlanoParcelamento.Opcao> o = PlanoParcelamento.opcoes(new BigDecimal("300.00"), 3, JUROS, 12);
		assertEquals(12, o.size());
		assertEquals("1x de R$ 300,00 (à vista)", o.get(0).rotulo());
		assertEquals("3x de R$ 100,00 sem juros", o.get(2).rotulo());
		assertFalse(o.get(2).comJuros());
		assertEquals(new BigDecimal("300.00"), o.get(2).total());
		PlanoParcelamento.Opcao quatro = o.get(3);
		assertTrue(quatro.comJuros());
		// Price: 300 * 0,0199 * 1,0199^4 / (1,0199^4 - 1) = 78,766...  (arredonda para cima no centavo)
		assertEquals(new BigDecimal("78.77"), quatro.valorParcela());
		assertEquals(new BigDecimal("315.08"), quatro.total());
		PlanoParcelamento.Opcao doze = o.get(11);
		assertEquals(new BigDecimal("28.36"), doze.valorParcela());
		assertEquals(new BigDecimal("340.32"), doze.total());
	}

	@Test
	void parcelaMinimaDeCincoReaisLimitaAsVezes() {
		List<PlanoParcelamento.Opcao> o = PlanoParcelamento.opcoes(new BigDecimal("12.00"), 3, JUROS, 12);
		assertEquals(2, o.size()); // 1x e 2x de 6,00; 3x daria 4,00
		assertTrue(PlanoParcelamento.opcao(new BigDecimal("12.00"), 3, 3, JUROS, 12).isEmpty());
	}

	@Test
	void jurosZeroParcelaTudoSemJuros() {
		PlanoParcelamento.Opcao o = PlanoParcelamento.opcao(new BigDecimal("120.00"), 12, 3, BigDecimal.ZERO, 12).orElseThrow();
		assertFalse(o.comJuros());
		assertEquals(new BigDecimal("10.00"), o.valorParcela());
		assertEquals(new BigDecimal("120.00"), o.total());
	}

	@Test
	void formataMilhar() {
		assertEquals("R$ 1.234,50", PlanoParcelamento.moeda(new BigDecimal("1234.5")));
	}
}
