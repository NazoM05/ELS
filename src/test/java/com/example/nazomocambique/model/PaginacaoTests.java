package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Barra de páginas: 2 antes e 2 depois da atual, e o botão da primeira quando ela fica longe. */
class PaginacaoTests {

	private static String barra(int atual, int total) {
		List<Paginacao.Item> itens = new Paginacao(atual, total, total * 20L, "/home", Map.of()).getItens();
		StringBuilder sb = new StringBuilder();
		for (Paginacao.Item i : itens) {
			if (sb.length() > 0) sb.append(' ');
			sb.append(i.isReticencias() ? "…" : i.isAtual() ? "[" + i.getNumero() + "]" : String.valueOf(i.getNumero()));
		}
		return sb.toString();
	}

	@Test
	void mostraDuasAntesEDuasDepois() {
		assertEquals("[1] 2 3", barra(1, 20));
		assertEquals("1 [2] 3 4", barra(2, 20));
		assertEquals("1 2 [3] 4 5", barra(3, 20));
		assertEquals("1 2 3 [4] 5 6", barra(4, 20), "falta só a página 2: mostra o número");
		assertEquals("1 … 8 9 [10] 11 12", barra(10, 20));
		assertEquals("1 … 18 19 [20]", barra(20, 20));
	}

	@Test
	void poucasPaginasSemReticencias() {
		assertEquals("1 [2]", barra(2, 2));
		assertEquals("1 2 [3] 4", barra(3, 4));
	}

	@Test
	void linksMantemFiltrosEPrimeiraSemNumero() {
		Paginacao p = new Paginacao(9, 12, 240, "/home", Map.of("busca", "bone"));
		assertEquals("/home?busca=bone", p.getItens().get(0).getUrl());
		assertEquals("/home?busca=bone&pagina=7", p.getItens().get(2).getUrl());
	}
}
