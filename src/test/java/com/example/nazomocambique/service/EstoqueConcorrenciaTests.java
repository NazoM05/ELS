package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Compras simultâneas do último estoque: só vendem o que existe, e cancelar devolve exatamente o que baixou.
 * Sem @Transactional no teste: cada thread usa a sua transação, como em requisições reais.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:estoque-concorrencia")
class EstoqueConcorrenciaTests {

	private static final int COMPRADORES = 8;
	private static final int ESTOQUE = 3;
	private static final AtomicLong SEQ = new AtomicLong(300_000_000L);

	@Autowired
	PedidoService pedidoService;
	@Autowired
	GestaoPedidoService gestao;
	@Autowired
	ProdutoRepository produtoRepository;
	@Autowired
	UsuarioRepository usuarioRepository;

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

	private Long usuario() {
		Usuario u = new Usuario();
		u.setUsername("estoque" + System.nanoTime() + "@teste.com");
		u.setNome("Comprador");
		u.setRole("ROLE_USUARIO");
		u.setCpf(cpfFicticio());
		return usuarioRepository.save(u).getId();
	}

	private static DadosEntrega entrega() {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Comprador");
		d.setCpf("529.982.247-25");
		d.setTelefone("(51) 99999-9999");
		d.setCep("01310-100");
		d.setEndereco("Avenida Paulista");
		d.setNumero("1000");
		d.setBairro("Bela Vista");
		d.setCidade("São Paulo");
		d.setUf("SP");
		d.setFormaPagamento("PIX");
		return d;
	}

	@Test
	void compraSimultaneaNuncaVendeMaisQueOEstoqueECancelarDevolve() throws Exception {
		Produto p = new Produto();
		p.setNome("Camiseta Concorrência " + System.nanoTime());
		p.setPreco(50.0f);
		p.setTamanho("M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("M", ESTOQUE);
		p.setEstoque(estoque);
		Long produtoId = produtoRepository.save(p).getId();

		List<Long> compradores = new ArrayList<>();
		for (int i = 0; i < COMPRADORES; i++) compradores.add(usuario());

		ExecutorService pool = Executors.newFixedThreadPool(COMPRADORES);
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<Pedido>> resultados = new ArrayList<>();
		for (Long uid : compradores) {
			resultados.add(pool.submit(() -> {
				largada.await();
				try {
					return pedidoService.finalizar(uid, entrega(), List.of(new ItemCarrinho(produtoId, "M", 1)));
				} catch (RuntimeException semEstoque) {
					return null;
				}
			}));
		}
		largada.countDown();

		List<Pedido> vendidos = new ArrayList<>();
		for (Future<Pedido> f : resultados) {
			Pedido ped = f.get(60, TimeUnit.SECONDS);
			if (ped != null) vendidos.add(ped);
		}
		pool.shutdown();

		assertEquals(ESTOQUE, vendidos.size(), "só podem sair tantos pedidos quanto o estoque");
		assertEquals(0, produtoRepository.findById(produtoId).orElseThrow().estoqueDoTamanho("M"));

		gestao.atualizar(vendidos.get(0).getCodigo(), StatusPedido.CANCELADO, "", "", "Teste");
		assertEquals(1, produtoRepository.findById(produtoId).orElseThrow().estoqueDoTamanho("M"),
				"cancelar devolve só a unidade daquele pedido");
	}
}
