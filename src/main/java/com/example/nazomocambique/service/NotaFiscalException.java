package com.example.nazomocambique.service;

/** Erro de regra/validação da nota fiscal, com mensagem pronta para mostrar na tela do pedido. */
public class NotaFiscalException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public NotaFiscalException(String mensagem) {
		super(mensagem);
	}

	public NotaFiscalException(String mensagem, Throwable causa) {
		super(mensagem, causa);
	}
}
