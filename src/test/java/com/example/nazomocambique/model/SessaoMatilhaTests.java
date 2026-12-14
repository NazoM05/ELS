package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class SessaoMatilhaTests {

	@Test
	void fraseSecretaComOuSemAcentoMaiusculaEPontuacao() {
		assertTrue(SessaoMatilha.ehAFrase("aproveitando o assunto"));
		assertTrue(SessaoMatilha.ehAFrase("  Aproveitando  o ASSUNTO... "));
		assertFalse(SessaoMatilha.ehAFrase("aproveitando"));
		assertFalse(SessaoMatilha.ehAFrase("aproveitando o assunto da camiseta"));
		assertFalse(SessaoMatilha.ehAFrase(null));
	}

	@Test
	void sessaoTemQuatroFilmesDiferentesComAmigoDaListaEResenhaDoJeitoCombinado() {
		for (long semente = 0; semente < 50; semente++) {
			List<SessaoMatilha.Resenha> r = SessaoMatilha.sortear(new Random(semente));
			assertEquals(SessaoMatilha.POR_SESSAO, r.size());
			assertEquals(r.size(), r.stream().map(SessaoMatilha.Resenha::titulo).distinct().count());
			// Só a 1ª resenha usa o bordão; as outras começam cada uma de um jeito
			assertTrue(r.get(0).texto().startsWith("Aproveitando o assunto, nesse fim de semana eu assisti " + r.get(0).titulo() + " com o " + r.get(0).amigo() + ". "));
			assertEquals(1, r.stream().filter(x -> x.texto().contains("Aproveitando o assunto")).count());
			assertEquals(r.size(), r.stream().map(x -> x.texto().substring(0, 12)).distinct().count());
			for (SessaoMatilha.Resenha x : r) {
				assertTrue(SessaoMatilha.AMIGOS.contains(x.amigo()));
				assertTrue(x.texto().contains(x.titulo()) && x.texto().contains(x.amigo()));
				assertTrue(x.patinhas() >= 1 && x.patinhas() <= 5);
			}
		}
	}
}
