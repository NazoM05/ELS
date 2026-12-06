package com.example.nazomocambique;

import java.util.concurrent.atomic.AtomicLong;

/**
 * CPFs fictícios VÁLIDOS (dígitos verificadores corretos) e diferentes a cada chamada, para os testes.
 * A coluna usuario.cpf é única e o banco H2 dos testes é compartilhado entre as classes: usar sempre o mesmo CPF
 * fazia o segundo teste falhar com DataIntegrityViolationException.
 */
public final class CpfDeTeste {

	private static final AtomicLong SEQUENCIA = new AtomicLong(100_000_000L + (System.nanoTime() % 400_000_000L));

	private CpfDeTeste() {
	}

	/** 11 dígitos, sem máscara. */
	public static String novo() {
		String base;
		do {
			base = String.format("%09d", SEQUENCIA.getAndIncrement() % 1_000_000_000L);
		} while (base.chars().distinct().count() == 1);
		int d1 = digito(base, 10);
		int d2 = digito(base + d1, 11);
		return base + d1 + d2;
	}

	/** Mesmo CPF com máscara 000.000.000-00, como a pessoa digita. */
	public static String comMascara(String cpf) {
		return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
	}

	private static int digito(String numeros, int pesoInicial) {
		int soma = 0;
		for (int i = 0; i < numeros.length(); i++) {
			soma += (numeros.charAt(i) - '0') * (pesoInicial - i);
		}
		int resto = (soma * 10) % 11;
		return resto == 10 ? 0 : resto;
	}
}
