package com.example.nazomocambique.service;

/** O Melhor Envio não respondeu, recusou o token ou devolveu algo inesperado. A loja segue com o frete de reserva. */
public class MelhorEnvioIndisponivelException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public MelhorEnvioIndisponivelException(String mensagem) {
		super(mensagem);
	}

	public MelhorEnvioIndisponivelException(String mensagem, Throwable causa) {
		super(mensagem, causa);
	}
}
