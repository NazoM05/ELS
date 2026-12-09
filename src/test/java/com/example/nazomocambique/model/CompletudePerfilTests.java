package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class CompletudePerfilTests {

	@Test
	void perfilVazioMostraTudoQueFalta() {
		CompletudePerfil c = CompletudePerfil.de(new Usuario(), 0);
		assertEquals(0, c.percentual());
		assertEquals(5, c.pendentes().size());
		assertFalse(c.isCompleto());
		assertEquals("enderecos", c.pendentes().get(4).ancora());
	}

	@Test
	void perfilCompletoChegaA100() {
		Usuario u = new Usuario();
		u.setNome("Thiago");
		u.setTelefone("51999999999");
		u.setCpf("52998224725");
		u.setDataNascimento(LocalDate.of(2005, 1, 1));
		CompletudePerfil c = CompletudePerfil.de(u, 1);
		assertEquals(100, c.percentual());
		assertTrue(c.isCompleto());
	}

	@Test
	void faltandoSoEnderecoFica80() {
		Usuario u = new Usuario();
		u.setNome("Thiago");
		u.setTelefone("51999999999");
		u.setCpf("52998224725");
		u.setDataNascimento(LocalDate.of(2005, 1, 1));
		CompletudePerfil c = CompletudePerfil.de(u, 0);
		assertEquals(80, c.percentual());
		assertEquals("Endereço de entrega", c.pendentes().get(0).rotulo());
	}
}
