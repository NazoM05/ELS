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
	record Pagamento(String id, String status, String referencia, BigDecimal valor) {
	}

	/** @throws PagamentoIndisponivelException se o gateway recusou ou não respondeu */
	Pix criarPix(SolicitacaoPix solicitacao);

	/** Cria cobrança de boleto ou cartão usando a página segura hospedada pelo Asaas. */
	default Cobranca criarCobrancaHospedada(SolicitacaoCobranca solicitacao) {
		throw new PagamentoIndisponivelException("Esta forma de pagamento não está disponível neste gateway.");
	}

	/** Vazio se o gateway não conhece esse pagamento. @throws PagamentoIndisponivelException se não respondeu */
	Optional<Pagamento> consultar(String paymentId);

	/** Solicita estorno integral de pagamento aprovado. Implementações sem suporte devem falhar explicitamente. */
	default void estornar(String paymentId) { throw new PagamentoIndisponivelException("Estorno automático não disponível neste gateway."); }
}
