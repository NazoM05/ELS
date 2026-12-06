package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.nazomocambique.model.MovimentoCarteira;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.MovimentoCarteiraRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Débitos simultâneos da mesma carteira não podem gastar o mesmo saldo duas vezes.
 * Sem @Transactional no teste: cada thread precisa da sua própria transação, como em duas requisições reais.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:carteira-concorrencia")
class CarteiraConcorrenciaTests {

	private static final int THREADS = 8;

	@Autowired
	private CarteiraService carteira;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private MovimentoCarteiraRepository movimentoRepository;

	private Long usuarioId;

	@BeforeEach
	void preparar() {
		Usuario u = new Usuario();
		u.setUsername("carteira-" + System.nanoTime() + "@teste.com");
		u.setNome("Carteira Concorrência");
		u.setRole("ROLE_USUARIO");
		u.setAtivo(true);
		usuarioId = usuarioRepository.save(u).getId();
		// Saldo inicial de 100,00 (crédito recente: não expira durante o teste)
		movimentoRepository.save(new MovimentoCarteira(usuarioRepository.getReferenceById(usuarioId),
				new BigDecimal("100.00"), "CREDITO", "TESTE-CREDITO-" + usuarioId, "Saldo inicial do teste"));
	}

	@AfterEach
	void limpar() {
		movimentoRepository.findByUsuarioIdOrderByCriadoEmDesc(usuarioId).forEach(movimentoRepository::delete);
		usuarioRepository.deleteById(usuarioId);
	}

	@Test
	void debitosSimultaneosNuncaDeixamOSaldoNegativo() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<Boolean>> resultados = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			String referencia = "TESTE-DEBITO-" + usuarioId + "-" + i;
			Callable<Boolean> tarefa = () -> {
				largada.await();
				try {
					carteira.debitar(usuarioId, new BigDecimal("30.00"), referencia);
					return true;
				} catch (IllegalArgumentException saldoInsuficiente) {
					return false;
				}
			};
			resultados.add(pool.submit(tarefa));
		}
		largada.countDown();

		int aprovados = 0;
		for (Future<Boolean> r : resultados) {
			if (r.get(30, TimeUnit.SECONDS)) {
				aprovados++;
			}
		}
		pool.shutdown();

		// 100,00 / 30,00 = 3 débitos cabem; os outros 5 precisam ser recusados
		assertEquals(3, aprovados);
		assertEquals(new BigDecimal("10.00"), carteira.saldo(usuarioId));
	}

	@Test
	void mesmaReferenciaDebitadaEmParaleloContaUmaVezSo() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<?>> resultados = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			resultados.add(pool.submit(() -> {
				largada.await();
				carteira.debitar(usuarioId, new BigDecimal("40.00"), "TESTE-MESMA-REF-" + usuarioId);
				return null;
			}));
		}
		largada.countDown();
		for (Future<?> r : resultados) {
			r.get(30, TimeUnit.SECONDS); // nenhuma thread pode estourar a restrição única da referência
		}
		pool.shutdown();

		assertEquals(new BigDecimal("60.00"), carteira.saldo(usuarioId));
	}
}
