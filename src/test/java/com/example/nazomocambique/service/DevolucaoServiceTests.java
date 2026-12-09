package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.SolicitacaoDevolucao;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.DevolucaoService.DevolucaoException;

/** Trocas e devoluções: só pedido entregue, dentro do prazo, uma por vez; a equipe responde. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:devolucao")
class DevolucaoServiceTests {

	private static final AtomicLong SEQ = new AtomicLong(400_000_000L);

	@Autowired
	DevolucaoService devolucoes;
	@Autowired
	PedidoService pedidoService;
	@Autowired
	GestaoPedidoService gestao;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	UsuarioRepository usuarioRepository;

	private Long usuarioId;
	private Pedido pedido;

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
		Produto p = new Produto();
		p.setNome("Camiseta Devolução " + System.nanoTime());
		p.setPreco(50.0f);
		p.setTamanho("M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", 5);
		p.setEstoque(estoque);
		Long produtoId = produtoRepository.save(p).getId();

		Usuario u = new Usuario();
		u.setUsername("devol" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Devolução");
		u.setRole("ROLE_USUARIO");
		u.setCpf(cpfFicticio());
		usuarioId = usuarioRepository.save(u).getId();

		DadosEntrega d = new DadosEntrega();
		d.setNome("Cliente Devolução");
		d.setCpf("529.982.247-25");
		d.setTelefone("(51) 99999-9999");
		d.setCep("01310-100");
		d.setEndereco("Avenida Paulista");
		d.setNumero("1000");
		d.setBairro("Bela Vista");
		d.setCidade("São Paulo");
		d.setUf("SP");
		d.setFormaPagamento("PIX");
		pedido = pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));
	}

	@Test
	void prazosContamDaEntrega() {
		LocalDateTime entrega = LocalDateTime.of(2026, 12, 1, 10, 0);
		assertEquals(3, DevolucaoService.opcoesNoPrazo(entrega, entrega.plusDays(7)).size());
		assertEquals(2, DevolucaoService.opcoesNoPrazo(entrega, entrega.plusDays(8)).size(), "desistência só até 7 dias");
		assertEquals(1, DevolucaoService.opcoesNoPrazo(entrega, entrega.plusDays(31)).size(), "só defeito depois de 30 dias");
		assertEquals(0, DevolucaoService.opcoesNoPrazo(entrega, entrega.plusDays(91)).size());
		assertEquals(0, DevolucaoService.opcoesNoPrazo(null, entrega).size());
	}

	@Test
	void naoEntregueNaoPodePedir() {
		assertTrue(devolucoes.opcoes(pedido.getId(), usuarioId).isEmpty());
		assertThrows(DevolucaoException.class,
				() -> devolucoes.solicitar(pedido.getId(), usuarioId, "TROCA", "Ficou grande, quero o P."));
	}

	@Test
	void fluxoCompletoComUmaSolicitacaoPorVez() {
		gestao.atualizar(pedido.getCodigo(), StatusPedido.PAGO, "", "", "Teste");
		gestao.atualizar(pedido.getCodigo(), StatusPedido.ENTREGUE, "", "", "Teste");
		assertEquals(3, devolucoes.opcoes(pedido.getId(), usuarioId).size());

		assertThrows(DevolucaoException.class, () -> devolucoes.solicitar(pedido.getId(), usuarioId, "TROCA", "curto"));
		assertThrows(DevolucaoException.class, () -> devolucoes.solicitar(pedido.getId(), 999_999L, "TROCA", "Ficou grande, quero o P."));
		SolicitacaoDevolucao s = devolucoes.solicitar(pedido.getId(), usuarioId, "TROCA", "Ficou grande, quero o P.");
		assertEquals(SolicitacaoDevolucao.ABERTA, s.getStatus());
		assertTrue(devolucoes.opcoes(pedido.getId(), usuarioId).isEmpty(), "uma em andamento por vez");
		assertThrows(DevolucaoException.class,
				() -> devolucoes.solicitar(pedido.getId(), usuarioId, "DEFEITO", "Também veio com defeito."));

		assertThrows(DevolucaoException.class,
				() -> devolucoes.responder(pedido.getCodigo(), s.getId(), SolicitacaoDevolucao.RECUSADA, "", "Ana"),
				"recusa exige explicação");
		devolucoes.responder(pedido.getCodigo(), s.getId(), SolicitacaoDevolucao.APROVADA, "Envie pelos Correios.", "Ana");
		devolucoes.responder(pedido.getCodigo(), s.getId(), SolicitacaoDevolucao.CONCLUIDA, "", "Ana");
		SolicitacaoDevolucao lida = devolucoes.doPedido(pedido.getId()).get(0);
		assertEquals(SolicitacaoDevolucao.CONCLUIDA, lida.getStatus());
		assertEquals("Envie pelos Correios.", lida.getResposta());
		assertThrows(DevolucaoException.class,
				() -> devolucoes.responder(pedido.getCodigo(), s.getId(), SolicitacaoDevolucao.APROVADA, "", "Ana"));
		assertEquals(3, devolucoes.opcoes(pedido.getId(), usuarioId).size(), "encerrada libera nova solicitação");
	}
}
