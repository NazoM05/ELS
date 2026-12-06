package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.model.ItemCarrinho;

/** Leitura do carrinho vindo do navegador: soma sem estourar int e sinalização de quantidade acima do limite. */
class LerItensCarrinhoTests {

	private static final int ACIMA_DO_LIMITE = PedidoService.MAX_QUANTIDADE_POR_ITEM + 1;

	@Test
	void somaQuantidadesDoMesmoProdutoETamanho() {
		List<ItemCarrinho> itens = PedidoService.lerItens(List.of("1:M:2", "1:M:3"));

		assertEquals(1, itens.size());
		assertEquals(5, itens.get(0).quantidade());
	}

	@Test
	void somaComIntegerMaxNaoViraNegativa() {
		// 50 + Integer.MAX_VALUE estourava int, dava negativo e Math.min escolhia o negativo.
		List<ItemCarrinho> itens = PedidoService.lerItens(List.of("1:M:50", "1:M:" + Integer.MAX_VALUE));

		assertEquals(1, itens.size());
		assertEquals(ACIMA_DO_LIMITE, itens.get(0).quantidade());
	}

	@Test
	void duasLinhasComIntegerMaxTambemNaoEstouram() {
		List<ItemCarrinho> itens = PedidoService.lerItens(
				List.of("1:M:" + Integer.MAX_VALUE, "1:M:" + Integer.MAX_VALUE));

		assertEquals(ACIMA_DO_LIMITE, itens.get(0).quantidade());
	}

	@Test
	void numeroAlemDeIntNaoEhDescartadoEmSilencio() {
		List<ItemCarrinho> itens = PedidoService.lerItens(List.of("1:M:99999999999"));

		assertEquals(1, itens.size());
		assertEquals(ACIMA_DO_LIMITE, itens.get(0).quantidade());
	}

	@Test
	void quantidadeNoLimiteContinuaValida() {
		List<ItemCarrinho> itens = PedidoService.lerItens(List.of("1:M:" + PedidoService.MAX_QUANTIDADE_POR_ITEM));

		assertEquals(PedidoService.MAX_QUANTIDADE_POR_ITEM, itens.get(0).quantidade());
	}

	@Test
	void zeroNegativoEMalformadoSaoIgnorados() {
		assertTrue(PedidoService.lerItens(List.of("1:M:0", "1:M:-5", "1:M:abc", "0:M:1", "1::1")).isEmpty());
	}
}
