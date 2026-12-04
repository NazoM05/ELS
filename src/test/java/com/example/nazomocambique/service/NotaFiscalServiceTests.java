package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.NotaFiscal;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusNotaFiscal;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.EmissorNotaFiscal.Resultado;

/** Nota fiscal: serviço com o provedor fiscal substituído por uma versão falsa (nenhuma chamada de rede). */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:nota-fiscal", "fiscal.enabled=true",
		"fiscal.token=token-de-teste", "fiscal.cnpj-emitente=12345678000199", "fiscal.uf-emitente=RS",
		"fiscal.ncm-padrao=61091000" })
class NotaFiscalServiceTests {

	/** Provedor de mentirinha (só nos testes). */
	static class EmissorFalso implements EmissorNotaFiscal {
		final AtomicInteger emissoes = new AtomicInteger();
		volatile StatusNotaFiscal proximaConsulta = StatusNotaFiscal.AUTORIZADA;

		@Override
		public Resultado emitir(String ref, Map<String, Object> payload) {
			emissoes.incrementAndGet();
			return new Resultado(StatusNotaFiscal.PROCESSANDO, "", "", "", "", "", "");
		}

		@Override
		public Optional<Resultado> consultar(String ref) {
			return Optional.of(new Resultado(proximaConsulta, "100", "1", "NFe0001", "https://homologacao.focusnfe.com.br/d.pdf",
					"https://homologacao.focusnfe.com.br/n.xml", "Autorizado o uso da NF-e"));
		}

		@Override
		public Resultado cancelar(String ref, String justificativa) {
			return new Resultado(StatusNotaFiscal.CANCELADA, "100", "1", "NFe0001", "", "", "Evento registrado");
		}
	}

	@TestConfiguration
	static class Config {
		@Bean
		@Primary
		EmissorFalso emissorFalso() {
			return new EmissorFalso();
		}
	}

	private static final AtomicLong SEQ = new AtomicLong(100_000_000L);

	@Autowired
	EmissorFalso falso;
	@Autowired
	NotaFiscalService notas;
	@Autowired
	GestaoPedidoService gestao;
	@Autowired
	PedidoService pedidoService;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	UsuarioRepository usuarioRepository;

	@Autowired
	com.example.nazomocambique.repository.PedidoRepository pedidoRepository;

	private String codigo;

	/** CPF válido e único (só dígitos), calculado a partir de um contador. */
	private static String cpfFicticio() {
		String base = String.valueOf(SEQ.incrementAndGet());
		int[] d = new int[11];
		for (int i = 0; i < 9; i++) d[i] = base.charAt(i) - '0';
		for (int k = 9; k < 11; k++) {
			int soma = 0;
			for (int i = 0; i < k; i++) soma += d[i] * (k + 1 - i);
			int dv = 11 - (soma % 11);
			d[k] = dv >= 10 ? 0 : dv;
		}
		StringBuilder sb = new StringBuilder();
		for (int x : d) sb.append(x);
		return sb.toString();
	}

	@BeforeEach
	void criarPedido() {
		falso.emissoes.set(0);
		falso.proximaConsulta = StatusNotaFiscal.AUTORIZADA;

		Produto p = new Produto();
		p.setNome("Camiseta Nota " + System.nanoTime());
		p.setPreco(50.0f);
		p.setTamanho("P,M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", 5);
		p.setEstoque(estoque);
		Long produtoId = produtoRepository.save(p).getId();

		Usuario u = new Usuario();
		u.setUsername("nota" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Nota");
		u.setRole("ROLE_USUARIO");
		u.setCpf(cpfFicticio());
		Long usuarioId = usuarioRepository.save(u).getId();

		DadosEntrega d = new DadosEntrega();
		d.setNome("Cliente Nota");
		d.setCpf("529.982.247-25"); // CPF fictício válido: o checkout exige CPF para a cobrança
		d.setTelefone("(51) 99999-9999");
		d.setCep("01310-100");
		d.setEndereco("Avenida Paulista");
		d.setNumero("1000");
		d.setBairro("Bela Vista");
		d.setCidade("São Paulo");
		d.setUf("SP");
		d.setFormaPagamento("PIX");
		Pedido pedido = pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 2)));
		codigo = pedido.getCodigo();
	}

	private void confirmarPagamento() {
		gestao.atualizar(codigo, StatusPedido.PAGO, "", "", "Teste");
	}

	@Test
	void naoEmiteAntesDoPagamento() {
		assertThrows(NotaFiscalException.class, () -> notas.emitir(codigo, "Teste", "teste"));
		assertEquals(0, falso.emissoes.get());
	}

	@Test
	void emiteFicaProcessandoEDoisCliquesNaoEmitemDuasNotas() {
		confirmarPagamento();
		NotaFiscal n = notas.emitir(codigo, "Teste", "teste");
		assertEquals(StatusNotaFiscal.PROCESSANDO, n.getStatus());
		assertThrows(NotaFiscalException.class, () -> notas.emitir(codigo, "Teste", "teste"));
		assertEquals(1, falso.emissoes.get());
	}

	@Test
	void atualizarAutorizaEGuardaDadosDoProvedor() {
		confirmarPagamento();
		notas.emitir(codigo, "Teste", "teste");
		NotaFiscal n = notas.atualizar(codigo, "Teste", "teste");
		assertEquals(StatusNotaFiscal.AUTORIZADA, n.getStatus());
		assertEquals("100", n.getNumero());
		assertEquals("NFe0001", n.getChaveAcesso());
		assertTrue(n.getAutorizadaEm() != null);
		assertTrue(notas.doPedido(codigo).orElseThrow().isAutorizada());
	}

	@Test
	void cancelarExigeJustificativaENotaAutorizada() {
		confirmarPagamento();
		notas.emitir(codigo, "Teste", "teste");
		assertThrows(NotaFiscalException.class, () -> notas.cancelar(codigo, "Erro de digitação no pedido", "T", "t"),
				"ainda não autorizada");
		notas.atualizar(codigo, "Teste", "teste");
		assertThrows(NotaFiscalException.class, () -> notas.cancelar(codigo, "curta", "T", "t"));
		NotaFiscal n = notas.cancelar(codigo, "Erro de digitação no pedido", "Teste", "teste");
		assertEquals(StatusNotaFiscal.CANCELADA, n.getStatus());
	}

	@Test
	void semCpfNaoEmite() {
		confirmarPagamento();
		Pedido p = gestao.buscarPorCodigo(codigo).orElseThrow();
		Usuario u = usuarioRepository.findById(p.getUsuario().getId()).orElseThrow();
		u.setCpf(null);
		usuarioRepository.save(u);
		// Pedido antigo, de antes de o checkout exigir CPF: sem CPF no pedido e sem CPF no perfil
		p.setCpfPagador(null);
		pedidoRepository.save(p);
		NotaFiscalException e = assertThrows(NotaFiscalException.class, () -> notas.emitir(codigo, "Teste", "teste"));
		assertTrue(e.getMessage().contains("CPF"));
		assertEquals(0, falso.emissoes.get());
	}
}
