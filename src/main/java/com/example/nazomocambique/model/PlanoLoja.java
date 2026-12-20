package com.example.nazomocambique.model;

import java.util.Locale;

/**
 * Pacote vendido para a loja (propriedade loja.plano / variável LOJA_PLANO). Decide quais formas de entrega existem.
 * <ul>
 * <li>VITRINE: catálogo sem pagamento no site; o carrinho vira um pedido pronto no WhatsApp da loja.</li>
 * <li>BASICO: só "Retirar na loja".</li>
 * <li>INTERMEDIARIO: entrega padrão (valor fixo por região) + retirada.</li>
 * <li>COMPLETO: tudo, inclusive transportadoras pelo Melhor Envio (nota fiscal segue FISCAL_ENABLED).</li>
 * </ul>
 */
public enum PlanoLoja {
	VITRINE("Vitrine"), BASICO("Básico"), INTERMEDIARIO("Intermediário"), COMPLETO("Completo");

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
		return this == INTERMEDIARIO || this == COMPLETO;
	}

	/** Básico: a retirada na loja é a única forma de receber. */
	public boolean soRetirada() {
		return this == BASICO;
	}

	/** Vitrine não tem checkout: pagamento e entrega são combinados no WhatsApp. */
	public boolean temCheckout() {
		return this != VITRINE;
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
