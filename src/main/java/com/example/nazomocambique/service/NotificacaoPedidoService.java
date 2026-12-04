package com.example.nazomocambique.service;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.example.nazomocambique.model.ConfiguracaoEmail;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.ConfiguracaoEmailRepository;
import com.example.nazomocambique.repository.PedidoRepository;

/**
 * E-mails de pedido (recebido, pago, enviado, entregue, cancelado). Escuta o aviso {@link PedidoStatusEvent}
 * DEPOIS que a transação do pedido foi gravada (se o pedido desfez, nenhum e-mail sai) e só envia se o
 * administrador ligou a chave em Admin > Pix, Cashback e e-mails. Desligada por padrão. Qualquer falha aqui é
 * registrada no log e nunca chega ao cliente nem ao fluxo de pagamento.
 */
@Service
public class NotificacaoPedidoService {

	private static final Logger LOG = LoggerFactory.getLogger(NotificacaoPedidoService.class);

	private final ConfiguracaoEmailRepository configuracoes;
	private final PedidoRepository pedidos;
	private final EnvioEmail envio;
	private final String urlBase;

	public NotificacaoPedidoService(ConfiguracaoEmailRepository configuracoes, PedidoRepository pedidos, EnvioEmail envio,
			@Value("${app.url-publica:${RENDER_EXTERNAL_URL:}}") String urlBase) {
		this.configuracoes = configuracoes;
		this.pedidos = pedidos;
		this.envio = envio;
		this.urlBase = urlBase == null ? "" : urlBase.trim();
	}

	/** Configuração atual (sem gravar nada: se ainda não existe, vem desligada). */
	public ConfiguracaoEmail configuracao() {
		return configuracoes.findById(1L).orElseGet(ConfiguracaoEmail::new);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	@Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
	public void aoMudarStatus(PedidoStatusEvent evento) {
		try {
			ConfiguracaoEmail cfg = configuracao();
			if (!cfg.enviaPara(evento.status()) || !envio.configurado()) return;
			Optional<Pedido> pedido = pedidos.findById(evento.pedidoId());
			if (pedido.isEmpty()) return;
			montar(pedido.get(), evento.status()).ifPresent(envio::enviar);
		} catch (RuntimeException e) {
			LOG.warn("E-mail de pedido {} não preparado: {}: {}", evento.pedidoId(), e.getClass().getSimpleName(), e.getMessage());
		}
	}

	/** Monta a mensagem do pedido para a etapa (vazio se a etapa não gera e-mail ou o cliente não tem e-mail). */
	Optional<MensagemEmail> montar(Pedido pedido, StatusPedido status) {
		var u = pedido.getUsuario();
		if (u == null) return Optional.empty();
		String destino = u.getEmail() == null || u.getEmail().isBlank() ? u.getUsername() : u.getEmail();
		if (destino == null || !destino.contains("@")) return Optional.empty();
		return EmailPedidoTemplate.montar(pedido, status, destino, urlBase);
	}
}
