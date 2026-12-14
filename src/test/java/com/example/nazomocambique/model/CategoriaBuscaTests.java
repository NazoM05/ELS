package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class CategoriaBuscaTests {

	@Test
	void nomeDaCategoriaNoSingularPluralSemAcentoViraACategoria() {
		assertEquals(Categoria.CALCA, Categoria.daBusca("calças"));
		assertEquals(Categoria.CALCA, Categoria.daBusca(" Calca "));
		assertEquals(Categoria.CALCA, Categoria.daBusca("CALÇA"));
		assertEquals(Categoria.MOLETOM, Categoria.daBusca("moletons"));
		assertEquals(Categoria.CAMISETA, Categoria.daBusca("Camisetas"));
		assertEquals(Categoria.CAMISA, Categoria.daBusca("camisa"));
		assertEquals(Categoria.BERMUDA, Categoria.daBusca("shorts"));
		assertEquals(Categoria.BERMUDA, Categoria.daBusca("bermudas"));
		assertEquals(Categoria.ACESSORIOS, Categoria.daBusca("acessório"));
		assertEquals(Categoria.VESTIDO, Categoria.daBusca("vestidos"));
	}

	@Test
	void buscaQueNaoESoACategoriaContinuaBuscaPorNome() {
		assertNull(Categoria.daBusca("calça preta"));
		assertNull(Categoria.daBusca("boné"));
		assertNull(Categoria.daBusca("e"));
		assertNull(Categoria.daBusca(""));
		assertNull(Categoria.daBusca(null));
	}
}
