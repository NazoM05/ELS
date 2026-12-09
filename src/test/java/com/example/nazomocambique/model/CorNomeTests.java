package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class CorNomeTests {

	private static String nome(String cor) {
		Produto p = new Produto();
		p.setCor(cor);
		return p.getCorNome();
	}

	@Test
	void codigoViraNomeDaPaleta() {
		assertEquals("Azul celeste", nome("#0d80bf"));
		assertEquals("Azul celeste", nome("#0D80BF"));
		assertEquals("Branco", nome("#fefefe"));
		assertEquals("Branco", nome("#fff"));
	}

	@Test
	void nomeCadastradoFicaComoEstaComPrimeiraMaiuscula() {
		assertEquals("Off-White", nome("Off-White"));
		assertEquals("Verde militar", nome("verde militar"));
	}

	@Test
	void semCorDevolveNull() {
		assertNull(nome(null));
		assertNull(nome("  "));
	}
}
