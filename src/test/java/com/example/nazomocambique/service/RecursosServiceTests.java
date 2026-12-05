package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.nazomocambique.model.Recursos;

class RecursosServiceTests {

	@TempDir
	Path pasta;

	private RecursosService novo() {
		RecursosService s = new RecursosService(pasta.resolve("config/recursos.properties"));
		s.carregar();
		return s;
	}

	@Test
	void padraoTemTudoLigado() {
		Recursos r = novo().obter();
		assertTrue(r.noturno() && r.favoritos() && r.carrossel() && r.acessBotao() && r.audio());
		assertEquals(4, r.daltonismo().size());
	}

	@Test
	void salvaERecarrega() throws IOException {
		RecursosService s = novo();
		s.salvar(new Recursos(false, true, false, true, Set.of("protanopia", "inventado"), false, true, false, true));

		Recursos r = novo().obter();
		assertFalse(r.noturno());
		assertFalse(r.carrossel());
		assertFalse(r.audio());
		assertFalse(r.fonte());
		assertEquals(Set.of("protanopia"), r.daltonismo()); // modo desconhecido é descartado
		assertTrue(r.json().contains("\"daltonismo\":[\"protanopia\"]"));
		assertTrue(r.json().contains("\"noturno\":false"));
	}

	@Test
	void restaurarPadraoVoltaTudoLigado() throws IOException {
		RecursosService s = novo();
		s.salvar(new Recursos(false, false, false, false, Set.of(), false, false, false, false));
		s.restaurarPadrao();
		assertEquals(Recursos.padrao(), s.obter());
		assertEquals(Recursos.padrao(), novo().obter());
	}
}
