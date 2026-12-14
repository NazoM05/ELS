package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

/** Gateway de pagamento (a implementação real é o AsaasClient; nos testes entra um falso). */
public interface GatewayPagamento {

	/** Dados para cobrar um Pix. A chave de idempotência evita cobrança duplicada se a chamada for repetida. */
	record SolicitacaoPix(String referencia, BigDecimal valor, String descricao, String email, String nome, String cpf,
			int minutosValidade, String chaveIdempotencia) {
	}

	/** Pix criado: código "copia e cola", imagem do QR Code em base64 e até quando vale. */
	record Pix(String paymentId, String status, String copiaECola, String qrBase64, OffsetDateTime expiraEm) {
	}

	record SolicitacaoCobranca(String referencia, BigDecimal valor, String descricao, String email,
			String nome, String cpf, String telefone, String cep, String endereco, String numero,
			String complemento, String bairro, String billingType, java.time.LocalDate vencimento) {
	}

	record Cobranca(String paymentId, String status, String invoiceUrl, String bankSlipUrl) {
	}

	/** Pagamento como o gateway informa (sempre consultado direto na API, nunca confiado do webhook). */
	record Pagamento(String id, String status, String referencia, BigDecimal valor, String parcelamentoId) {
		/** À vista (sem parcelamento no gateway). */
		public Pagamento(String id, String status, String referencia, BigDecimal valor) {
			this(id, status, referencia, valor, null);
		}

		public boolean parcelado() {
			return parcelamentoId != null && !parcelamentoId.isBlank();
		}
	}

	/**
	 * Cartão em mais de uma vez: quantas parcelas e o total cobrado no cartão (com juros, quando houver).
	 * null nas solicitações = à vista, no valor da cobrança.
	 */
	record Parcelamento(int vezes, BigDecimal total) {
	}

	/**
	 * Cobrança de cartão de crédito feita direto na API (sem página hospedada). Os dados do cartão só passam pela
	 * requisição e nunca são gravados. "cobranca" traz os dados do cliente/pedido (billingType CREDIT_CARD);
	 * os campos "titular*" são o titular do cartão exigido pelo Asaas (antifraude); "ip" é o IP do comprador.
	 */
	record SolicitacaoCartao(SolicitacaoCobranca cobranca, com.example.nazomocambique.model.DadosCartao cartao,
			String titularEmail, String titularCpf, String titularCep, String titularNumero,
			String titularComplemento, String titularTelefone, String ip, Parcelamento parcelamento) {
		public SolicitacaoCartao(SolicitacaoCobranca cobranca, com.example.nazomocambique.model.DadosCartao cartao,
				String titularEmail, String titularCpf, String titularCep, String titularNumero,
				String titularComplemento, String titularTelefone, String ip) {
			this(cobranca, cartao, titularEmail, titularCpf, titularCep, titularNumero, titularComplemento, titularTelefone, ip, null);
		}
	}

	/**
	 * Guardar um cartão na carteira (tokenização): o gateway valida o cartão, devolve um token e a loja guarda só o
	 * token. Os dados do cartão só passam pela requisição. "usuarioId" amarra o token a um cliente fixo do gateway
	 * (o token só serve para cobranças desse cliente); os demais campos são o titular exigido pelo Asaas.
	 */
	record SolicitacaoTokenizacao(Long usuarioId, com.example.nazomocambique.model.DadosCartao cartao, String nome,
			String email, String cpf, String telefone, String cep, String endereco, String numero, String complemento,
			String bairro, String ip) {
	}

	/** Cartão tokenizado: token, bandeira e 4 últimos dígitos (nunca o número completo). */
	record CartaoTokenizado(String token, String bandeira, String finalCartao) {
	}

	/** Cobrança paga com um cartão já guardado na carteira (só o token, sem número nem CVV). */
	record SolicitacaoCartaoSalvo(SolicitacaoCobranca cobranca, Long usuarioId, String token, String ip,
			Parcelamento parcelamento) {
		public SolicitacaoCartaoSalvo(SolicitacaoCobranca cobranca, Long usuarioId, String token, String ip) {
			this(cobranca, usuarioId, token, ip, null);
		}
	}

	/** @throws PagamentoIndisponivelException se o gateway recusou ou não respondeu */
	Pix criarPix(SolicitacaoPix solicitacao);

	/**
	 * Valida o cartão no gateway e devolve o token para guardar na carteira.
	 * @throws CartaoRecusadoException se o cartão não foi aceito
	 * @throws PagamentoIndisponivelException se o gateway não respondeu
	 */
	default CartaoTokenizado tokenizarCartao(SolicitacaoTokenizacao solicitacao) {
		throw new PagamentoIndisponivelException("Guardar cartão não está disponível neste gateway.");
	}

	/**
	 * Cria (ou reaproveita) a cobrança do pedido e paga com o token de um cartão da carteira.
	 * @throws CartaoRecusadoException se o cartão não foi aprovado
	 * @throws PagamentoIndisponivelException se o gateway não respondeu
	 */
	default Pagamento pagarComCartaoSalvo(SolicitacaoCartaoSalvo solicitacao) {
		throw new PagamentoIndisponivelException("Pagamento com cartão salvo não disponível neste gateway.");
	}

	/**
	 * Cria (ou reaproveita) a cobrança do pedido e paga com o cartão informado.
	 * @throws CartaoRecusadoException se o cartão não foi aprovado
	 * @throws PagamentoIndisponivelException se o gateway não respondeu
	 */
	default Pagamento pagarComCartao(SolicitacaoCartao solicitacao) {
		throw new PagamentoIndisponivelException("Pagamento com cartão não disponível neste gateway.");
	}

	/** Cria cobrança de boleto ou cartão usando a página segura hospedada pelo Asaas. */
	default Cobranca criarCobrancaHospedada(SolicitacaoCobranca solicitacao) {
		throw new PagamentoIndisponivelException("Esta forma de pagamento não está disponível neste gateway.");
	}

	/** Vazio se o gateway não conhece esse pagamento. @throws PagamentoIndisponivelException se não respondeu */
	Optional<Pagamento> consultar(String paymentId);

	/**
	 * Solicita estorno integral de pagamento aprovado. Se o pagamento for uma parcela de um parcelamento no cartão,
	 * estorna o parcelamento inteiro. Implementações sem suporte devem falhar explicitamente.
	 */
	default void estornar(String paymentId) { throw new PagamentoIndisponivelException("Estorno automático não disponível neste gateway."); }

	/**
	 * Boleto pago não volta sozinho: o gateway abre o reembolso e devolve o link onde o comprador informa a conta
	 * bancária para receber. Retorna esse link.
	 */
	default String estornarBoleto(String paymentId) { throw new PagamentoIndisponivelException("Estorno de boleto não disponível neste gateway."); }

	/** Encerramento de conta: apaga e-mail, telefone e endereço do cliente com esta referência externa (se existir). */
	default void apagarContatoDoCliente(String referenciaExterna) { }
}
