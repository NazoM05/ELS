package com.example.nazomocambique.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.example.nazomocambique.config.AsaasProperties;

/**
 * Depois que o encerramento da conta é gravado, apaga e-mail, telefone e endereço dos cadastros de cliente no Asaas.
 * Nome e CPF ficam: estão ligados às cobranças pagas (obrigação fiscal e estornos). Roda fora da transação e em outra
 * thread: o Asaas fora do ar nunca desfaz nem atrasa o encerramento.
 */
@Component
public class AsaasClienteEncerradoListener {

	private static final Logger LOG = LoggerFactory.getLogger(AsaasClienteEncerradoListener.class);

	private final AsaasProperties props;
	private final GatewayPagamento gateway;

	public AsaasClienteEncerradoListener(AsaasProperties props, @Qualifier("asaasClient") GatewayPagamento gateway) {
		this.props = props;
		this.gateway = gateway;
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void aoAnonimizar(ContaAnonimizadaEvent evento) {
		if (!props.configurado()) {
			return;
		}
		int falhas = 0;
		for (String referencia : evento.referenciasAsaas()) {
			try {
				gateway.apagarContatoDoCliente(referencia);
			} catch (RuntimeException e) {
				falhas++;
				// shortcut: sem nova tentativa automática; a falha só fica no log (sem dado pessoal). Se acontecer, criar fila de pendências.
				LOG.warn("Contato do cliente {} não apagado no Asaas: {}", referencia, e.getClass().getSimpleName());
			}
		}
		if (falhas == 0) {
			LOG.info("Contato apagado no Asaas para a conta {} ({} cadastro(s) conferido(s)).", evento.usuarioId(), evento.referenciasAsaas().size());
		}
	}
}
