package com.example.nazomocambique.model;

/** Situação da nota fiscal (NF-e) de um pedido. Gravada pelo nome da constante. */
public enum StatusNotaFiscal {
	PENDENTE("Enviando", "aguardando"),
	PROCESSANDO("Aguardando a SEFAZ", "aguardando"),
	AUTORIZADA("Autorizada", "pago"),
	REJEITADA("Rejeitada", "cancelado"),
	CANCELADA("Cancelada", "cancelado");

	private final String rotulo;
	private final String classe;

	StatusNotaFiscal(String rotulo, String classe) {
		this.rotulo = rotulo;
		this.classe = classe;
	}

	public String getRotulo() {
		return rotulo;
	}

	/** Sufixo da classe CSS "status-pedido-*" (reaproveita as cores das etapas do pedido). */
	public String getClasse() {
		return classe;
	}

	/** Ainda esperando resposta da SEFAZ/provedor. */
	public boolean isEmAndamento() {
		return this == PENDENTE || this == PROCESSANDO;
	}
}
