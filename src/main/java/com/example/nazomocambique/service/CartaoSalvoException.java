package com.example.nazomocambique.service;

/** Regra da carteira de cartões não atendida (limite, cartão repetido, perfil incompleto...). A mensagem é segura para o cliente. */
public class CartaoSalvoException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public CartaoSalvoException(String mensagem) {
		super(mensagem);
	}
}
