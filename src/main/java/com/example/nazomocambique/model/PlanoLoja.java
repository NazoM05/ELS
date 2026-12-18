package com.example.nazomocambique.model;

import java.util.Locale;

/**
 * Pacote vendido para a loja (propriedade loja.plano / variável LOJA_PLANO). Decide quais formas de entrega existem.
 * <ul>
 * <li>BASICO: só "Retirar na loja".</li>
 * <li>INTERMEDIARIO: entrega padrão (valor fixo por região) + retirada.</li>
 * <li>COMPLETO: tudo, inclusive transportadoras pelo Melhor Envio (nota fiscal segue FISCAL_ENABLED).</li>
 * </ul>
 */
public enum PlanoLoja {
	BASICO("Básico"), INTERMEDIARIO("Intermediário"), COMPLETO("Completo");

	private final String nome;

	PlanoLoja(String nome) {
		this.nome = nome;
	}

	public String getNome() {
		return nome;
	}

	public boolean temMelhorEnvio() {
		return this == COMPLETO;
	}

	public boolean temEntrega() {
		return this != BASICO;
	}

	/** Valor desconhecido ou vazio vira COMPLETO, para não tirar função de uma loja por erro de digitação. */
	public static PlanoLoja de(String texto) {
		try {
			return valueOf(texto == null ? "" : texto.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return COMPLETO;
		}
	}
}
