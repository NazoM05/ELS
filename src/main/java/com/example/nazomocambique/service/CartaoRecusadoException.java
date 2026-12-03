package com.example.nazomocambique.service;

/**
 * O Asaas/operadora não aprovou o cartão (dados errados, sem limite, bloqueado...). A mensagem é segura para mostrar
 * ao cliente; o pedido continua aguardando pagamento e ele pode tentar de novo com o mesmo cartão ou outro.
 */
public class CartaoRecusadoException extends PagamentoIndisponivelException {

	private static final long serialVersionUID = 1L;

	public CartaoRecusadoException(String mensagem) {
		super(mensagem);
	}

	public CartaoRecusadoException(String mensagem, Throwable causa) {
		super(mensagem, causa);
	}
}
