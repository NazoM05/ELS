package com.example.nazomocambique.service;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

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

/** Fluxo completo da NF-e simulada: só fiscal.enabled=true e ambiente=simulado (sem token, CNPJ nem provedor). */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:nota-simulada", "fiscal.enabled=true",
		"fiscal.ambiente=simulado" })
@AutoConfigureMockMvc
class NfeSimuladaFluxoTests {

	@Autowired
	MockMvc mvc;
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

	private static final java.util.concurrent.atomic.AtomicLong SEQ = new java.util.concurrent.atomic.AtomicLong(200_000_000L);

	/** CPF válido e único (só dígitos): a coluna de CPF do usuário é única. */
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

	private String codigo;
	private Long pedidoId;
	private String login;

	@BeforeEach
	void criarPedido() {
		Produto p = new Produto();
		p.setNome("Camiseta Simulada " + System.nanoTime());
		p.setPreco(50.0f);
		p.setTamanho("P,M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", 5);
		p.setEstoque(estoque);
		Long produtoId = produtoRepository.save(p).getId();

		login = "sim" + System.nanoTime() + "@teste.com";
		Usuario u = new Usuario();
		u.setUsername(login);
		u.setNome("Cliente Simulado");
		u.setRole("ROLE_USUARIO");
		u.setCpf(cpfFicticio());
		Long usuarioId = usuarioRepository.save(u).getId();

		DadosEntrega d = new DadosEntrega();
		d.setNome("Cliente Simulado");
		d.setCpf("529.982.247-25");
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
		pedidoId = pedido.getId();
		gestao.atualizar(codigo, StatusPedido.PAGO, "", "", "Teste");
	}

	private NotaFiscal nota() {
		return notas.doPedido(codigo).orElseGet(() -> notas.emitir(codigo, "Teste", "teste"));
	}

	@Test
	void notaNasceAutorizadaFicticiaSemProvedor() {
		NotaFiscal n = nota();
		assertEquals(StatusNotaFiscal.AUTORIZADA, n.getStatus());
		assertEquals(EmissorSimulado.DANFE_SIMULADA, n.getUrlDanfe());
		assertTrue(n.getChaveAcesso().startsWith("00"));
		assertTrue(notas.simuladaDoPedido(codigo).isPresent());
	}

	@Test
	void adminVeADanfeSimuladaComAvisoDeSemValorFiscal() throws Exception {
		nota();
		mvc.perform(get("/admin/pedidos/" + codigo + "/nota-fiscal/simulada").with(user("admin").roles("ADMIN")))
				.andExpect(status().isOk()).andExpect(content().string(containsString("SEM VALOR FISCAL")))
				.andExpect(content().string(containsString("***.982.247-**")));
		mvc.perform(get("/admin/pedidos/" + codigo + "/nota-fiscal/danfe").with(user("admin").roles("ADMIN")))
				.andExpect(redirectedUrl("/admin/pedidos/" + codigo + "/nota-fiscal/simulada"));
	}

	@Test
	void clienteVeSuaNotaMasOutroClienteNao() throws Exception {
		nota();
		mvc.perform(get("/pedido/" + pedidoId + "/nota-fiscal/simulada").with(user(login).roles("USUARIO")))
				.andExpect(status().isOk()).andExpect(content().string(containsString("SEM VALOR FISCAL")));
		mvc.perform(get("/pedido/" + pedidoId + "/nota-fiscal/danfe").with(user(login).roles("USUARIO")))
				.andExpect(redirectedUrl("/pedido/" + pedidoId + "/nota-fiscal/simulada"));
		Usuario outro = new Usuario();
		outro.setUsername("outro" + System.nanoTime() + "@teste.com");
		outro.setNome("Outro Cliente");
		outro.setRole("ROLE_USUARIO");
		outro.setCpf(cpfFicticio());
		usuarioRepository.save(outro);
		mvc.perform(get("/pedido/" + pedidoId + "/nota-fiscal/simulada").with(user(outro.getUsername()).roles("USUARIO")))
				.andExpect(status().is4xxClientError());
		mvc.perform(get("/admin/pedidos/" + codigo + "/nota-fiscal/simulada").with(user(login).roles("USUARIO")))
				.andExpect(result -> assertTrue(result.getResponse().getStatus() != 200, "cliente não abre a nota do painel admin"));
	}
}
