package com.example.nazomocambique.securityconfig;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.nazomocambique.service.CartaoRecusadoException;

/**
 * Freio contra "card testing" (fraudador testando cartões roubados na loja): toda tentativa que manda um cartão ao
 * Asaas (pagar no checkout, pagar de novo um pedido pendente, guardar na carteira) conta para a conta e para o IP.
 * Passou do limite, a tentativa é recusada antes de chegar ao Asaas, com a mesma exceção de cartão recusado
 * (as telas já mostram a mensagem). Cliente legítimo raramente passa de 2 ou 3 tentativas.
 */
@Component
public class LimiteCartao {

	private static final Logger log = LoggerFactory.getLogger(LimiteCartao.class);
	public static final int POR_CONTA = 8;
	public static final int POR_IP = 20;

	private final LimitadorTentativas porConta = new LimitadorTentativas(POR_CONTA, Duration.ofHours(1));
	private final LimitadorTentativas porIp = new LimitadorTentativas(POR_IP, Duration.ofHours(1));

	/** Registra uma tentativa com cartão. @throws CartaoRecusadoException se a conta ou o IP passaram do limite */
	public void registrar(Long usuarioId, String ip) {
		String conta = "u:" + usuarioId;
		String origem = ip == null || ip.isBlank() ? "ip:desconhecido" : "ip:" + ip;
		if (porConta.bloqueado(conta) || porIp.bloqueado(origem)) {
			log.warn("Tentativas com cartão bloqueadas por excesso (conta {}).", usuarioId);
			throw new CartaoRecusadoException(
					"Muitas tentativas com cartão em pouco tempo. Aguarde uma hora ou pague com Pix.");
		}
		porConta.registrar(conta);
		porIp.registrar(origem);
	}
}
