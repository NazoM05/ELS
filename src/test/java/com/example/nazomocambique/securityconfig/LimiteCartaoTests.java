package com.example.nazomocambique.securityconfig;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.service.CartaoRecusadoException;

class LimiteCartaoTests {

	@Test
	void contaPassaDoLimiteEOutraContaContinuaPodendo() {
		LimiteCartao limite = new LimiteCartao();
		for (int i = 0; i < LimiteCartao.POR_CONTA; i++) {
			int n = i;
			assertDoesNotThrow(() -> limite.registrar(1L, "10.0.0." + n)); // IPs diferentes: só a conta acumula
		}
		assertThrows(CartaoRecusadoException.class, () -> limite.registrar(1L, "10.0.0.99"));
		assertDoesNotThrow(() -> limite.registrar(2L, "10.0.0.99"));
	}

	@Test
	void ipPassaDoLimiteMesmoTrocandoDeConta() {
		LimiteCartao limite = new LimiteCartao();
		for (long conta = 1; conta <= LimiteCartao.POR_IP; conta++) {
			long c = conta;
			assertDoesNotThrow(() -> limite.registrar(c, "200.1.1.1"));
		}
		assertThrows(CartaoRecusadoException.class, () -> limite.registrar(999L, "200.1.1.1"));
	}
}
