package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import com.example.nazomocambique.model.Avaliacao;
import com.example.nazomocambique.model.AvisoEstoque;
import com.example.nazomocambique.model.CarrinhoSalvo;
import com.example.nazomocambique.model.CartaoSalvo;
import com.example.nazomocambique.model.CodigoRedefinicaoSenha;
import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Encerramento voluntário ponta a ponta, num banco de verdade (H2), sem mocks. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:encerramento-conta")
class EncerramentoContaIntegracaoTests {

	static final String SENHA = "senha1234";

	@Autowired ContaService contas;
	@Autowired GestaoUsuarioService gestao;
	@Autowired UsuarioRepository usuarios;
	@Autowired EnderecoUsuarioRepository enderecos;
	@Autowired CartaoSalvoRepository cartoes;
	@Autowired AvisoEstoqueRepository avisos;
	@Autowired AvaliacaoRepository avaliacoes;
	@Autowired CarrinhoSalvoRepository carrinhos;
	@Autowired CodigoRedefinicaoSenhaRepository codigos;
	@Autowired ProdutoRepository produtos;

	static Usuario clienteComDados(String email, ContaService contas, UsuarioRepository usuarios,
			EnderecoUsuarioRepository enderecos, CartaoSalvoRepository cartoes, AvisoEstoqueRepository avisos,
			AvaliacaoRepository avaliacoes, CarrinhoSalvoRepository carrinhos, CodigoRedefinicaoSenhaRepository codigos,
			ProdutoRepository produtos) {
		assertTrue(contas.cadastrar("Pessoa Real", email, SENHA, SENHA).isEmpty());
		Usuario u = usuarios.findByUsername(email).orElseThrow();
		u.setCpf("52998224725");
		u.setTelefone("51999990000");
		u.setCidade("Gravataí");
		usuarios.save(u);
		EnderecoUsuario e = new EnderecoUsuario();
		e.setUsuarioId(u.getId());
		e.setCep("94000000");
		e.setEndereco("Rua Real");
		e.setNumero("10");
		e.setBairro("Centro");
		e.setCidade("Gravataí");
		e.setUf("RS");
		enderecos.save(e);
		cartoes.save(new CartaoSalvo(u, "tok-" + u.getId(), "VISA", "1234", "PESSOA REAL", "12", "2030", true));
		Long produtoId = produtos.findAll().get(0).getId();
		avisos.save(new AvisoEstoque(produtoId, "M", email));
		Avaliacao a = new Avaliacao();
		a.setProdutoId(produtoId);
		a.setUsuarioId(u.getId());
		a.setNomeExibicao("Pessoa");
		a.setNota(5);
		a.setComentario("Moro na Rua Real, 10");
		a.setCriadoEm(LocalDateTime.now());
		avaliacoes.save(a);
		CarrinhoSalvo c = new CarrinhoSalvo();
		c.setUsuarioId(u.getId());
		c.setItens("[]");
		c.setAtualizadoEm(LocalDateTime.now());
		carrinhos.save(c);
		codigos.save(new CodigoRedefinicaoSenha(u, "hash", LocalDateTime.now(), LocalDateTime.now().plusMinutes(15)));
		return u;
	}

	@Test
	void encerramentoAnonimizaTudoQueEDispensavelEContaNaoVoltaAEntrar() {
		String email = "encerra.tudo@exemplo.com";
		Usuario u = clienteComDados(email, contas, usuarios, enderecos, cartoes, avisos, avaliacoes, carrinhos, codigos, produtos);
		Long id = u.getId();

		Map<String, String> erros = contas.encerrarConta(id, SENHA);
		assertTrue(erros.isEmpty(), erros::toString);

		Usuario depois = usuarios.findById(id).orElseThrow();
		assertFalse(depois.getAtivo());
		assertTrue(depois.isEncerramentoSolicitadoPeloUsuario());
		assertNotNull(depois.getDadosAnonimizadosEm());
		assertEquals("Conta encerrada", depois.getNome());
		assertEquals("conta-encerrada-" + id + "@invalid.local", depois.getUsername());
		assertNull(depois.getSenha());
		assertNull(depois.getCpf());
		assertNull(depois.getTelefone());
		assertNull(depois.getCidade());
		assertTrue(enderecos.findAll().stream().noneMatch(x -> id.equals(x.getUsuarioId())));
		assertTrue(cartoes.findAll().stream().noneMatch(x -> id.equals(x.getUsuario().getId())));
		assertTrue(avisos.findAll().stream().noneMatch(x -> email.equalsIgnoreCase(x.getEmail())));
		assertFalse(carrinhos.existsById(id));
		assertTrue(codigos.findAll().stream().noneMatch(x -> id.equals(x.getUsuario().getId())));
		Avaliacao a = avaliacoes.findAll().stream().filter(x -> id.equals(x.getUsuarioId())).findFirst().orElseThrow();
		assertEquals("Cliente", a.getNomeExibicao());
		assertNull(a.getComentario());
		assertEquals(5, a.getNota());

		// o e-mail antigo não identifica mais ninguém, e o admin não consegue "ressuscitar" a conta
		assertThrows(UsernameNotFoundException.class, () -> contas.loadUserByUsername(email));
		assertFalse(contas.loadUserByUsername(depois.getUsername()).isEnabled());
		assertThrows(GestaoUsuarioService.GestaoUsuarioException.class, () -> gestao.alterarAtivo(id, true, "admin@teste"));
		assertFalse(usuarios.findById(id).orElseThrow().getAtivo());
	}
}
