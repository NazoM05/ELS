package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Falha no meio do encerramento (última etapa da anonimização): nada pode ficar pela metade. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:encerramento-atomico")
class EncerramentoContaAtomicoTests {

	@MockitoBean CodigoRedefinicaoSenhaRepository codigos;

	@Autowired ContaService contas;
	@Autowired UsuarioRepository usuarios;
	@Autowired EnderecoUsuarioRepository enderecos;
	@Autowired CartaoSalvoRepository cartoes;
	@Autowired AvisoEstoqueRepository avisos;
	@Autowired AvaliacaoRepository avaliacoes;
	@Autowired CarrinhoSalvoRepository carrinhos;
	@Autowired ProdutoRepository produtos;

	@Test
	void falhaNoMeioDesfazTudoEAContaContinuaAtiva() {
		String email = "encerra.falha@exemplo.com";
		Usuario u = EncerramentoContaIntegracaoTests.clienteComDados(email, contas, usuarios, enderecos, cartoes, avisos,
				avaliacoes, carrinhos, codigos, produtos);
		Long id = u.getId();
		doThrow(new IllegalStateException("falha simulada")).when(codigos).deleteByUsuario(any());

		assertThrows(IllegalStateException.class, () -> contas.encerrarConta(id, EncerramentoContaIntegracaoTests.SENHA));

		Usuario depois = usuarios.findById(id).orElseThrow();
		assertTrue(depois.getAtivo());
		assertFalse(depois.isEncerramentoSolicitadoPeloUsuario());
		assertNull(depois.getDadosAnonimizadosEm());
		assertEquals(email, depois.getUsername());
		assertEquals("52998224725", depois.getCpf());
		assertTrue(enderecos.findAll().stream().anyMatch(x -> id.equals(x.getUsuarioId())));
		assertTrue(cartoes.findAll().stream().anyMatch(x -> id.equals(x.getUsuario().getId())));
		assertTrue(carrinhos.existsById(id));
		assertTrue(avaliacoes.findAll().stream().anyMatch(x -> id.equals(x.getUsuarioId()) && x.getComentario() != null));
	}
}
