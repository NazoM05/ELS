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
			for (SessaoMatilha.Resenha x : r) {
				assertTrue(SessaoMatilha.AMIGOS.contains(x.amigo()));
				assertTrue(x.texto().startsWith("Aproveitando o assunto, nesse fim de semana eu assisti " + x.titulo() + " com o " + x.amigo() + ". "));
				assertTrue(x.patinhas() >= 1 && x.patinhas() <= 5);
			}
		}
	}
}
