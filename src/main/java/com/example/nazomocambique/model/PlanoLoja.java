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
	VITRINE("Vitrine", "Catálogo sem pagamento no site: o carrinho vira uma mensagem pronta no WhatsApp da loja.",
			"Brechó ou boutique que já vende pelo Instagram e fecha tudo na conversa."),
	BASICO("Básico", "Pagamento pelo site (Pix, cartão ou boleto) e o cliente busca o pedido na loja.",
			"Loja de bairro que não faz entrega, só separa e entrega no balcão."),
	INTERMEDIARIO("Intermediário", "Pagamento pelo site e entrega com valor fixo por região, além da retirada.",
			"Loja que entrega na cidade com motoboy ou Uber Flash por um preço combinado."),
	COMPLETO("Completo", "Tudo: transportadoras pelo Melhor Envio com frete e prazo calculados, rastreio e nota fiscal.",
			"Loja que vende para o Brasil todo pelos Correios e Jadlog.");

	private final String nome;
	private final String descricao;
	private final String exemplo;

	PlanoLoja(String nome, String descricao, String exemplo) {
		this.nome = nome;
		this.descricao = descricao;
		this.exemplo = exemplo;
	}

	public String getDescricao() {
		return descricao;
	}

	public String getExemplo() {
		return exemplo;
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
