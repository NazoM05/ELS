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

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.ConfiguracaoEmail;
import com.example.nazomocambique.model.NotaFiscal;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.ConfiguracaoEmailRepository;
import com.example.nazomocambique.repository.NotaFiscalRepository;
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
	private final NotaFiscalRepository notas;
	private final FiscalProperties fiscal;
	private final String urlBase;

	public NotificacaoPedidoService(ConfiguracaoEmailRepository configuracoes, PedidoRepository pedidos, EnvioEmail envio,
			NotaFiscalRepository notas, FiscalProperties fiscal,
			@Value("${app.url-publica:${RENDER_EXTERNAL_URL:}}") String urlBase) {
		this.configuracoes = configuracoes;
		this.pedidos = pedidos;
		this.envio = envio;
		this.notas = notas;
		this.fiscal = fiscal;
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

	/** A NF-e foi autorizada: manda ao cliente a DANFE simplificada com número e chave (mesma chave "pagamento confirmado"). */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	@Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
	public void aoAutorizarNota(NotaFiscalAutorizadaEvent evento) {
		try {
			ConfiguracaoEmail cfg = configuracao();
			if (!cfg.enviaPara(StatusPedido.PAGO) || !envio.configurado()) return;
			Optional<Pedido> pedido = pedidos.findById(evento.pedidoId());
			Optional<NotaFiscal> nota = notas.findByPedidoId(evento.pedidoId());
			if (pedido.isEmpty() || nota.isEmpty() || !nota.get().isAutorizada()) return;
			montarNota(pedido.get(), nota.get()).ifPresent(envio::enviar);
		} catch (RuntimeException e) {
			LOG.warn("E-mail da nota do pedido {} não preparado: {}: {}", evento.pedidoId(), e.getClass().getSimpleName(), e.getMessage());
		}
	}

	Optional<MensagemEmail> montarNota(Pedido pedido, NotaFiscal nota) {
		String destino = destinoDe(pedido);
		if (destino == null) return Optional.empty();
		return EmailPedidoTemplate.montarNota(pedido, destino, urlBase, danfeDe(nota));
	}

	/** Resumo fiscal para o bloco "DANFE simplificada": com a nota, se houver; sem ela, só o aviso de que está sendo emitida. */
	EmailPedidoTemplate.DanfeResumo danfeDe(NotaFiscal nota) {
		boolean ligado = fiscal.configurado();
		boolean homologacao = !"producao".equalsIgnoreCase(fiscal.ambiente()) && !fiscal.simulado();
		if (nota == null || !nota.isAutorizada()) {
			return EmailPedidoTemplate.DanfeResumo.semNota(ligado, homologacao, fiscal.cnpjEmitente());
		}
		String url = nota.getUrlDanfe();
		if (EmissorSimulado.DANFE_SIMULADA.equals(url)) { // a DANFE simulada é uma página da própria loja (exige login)
			url = urlBase.isBlank() ? null : urlBase.replaceAll("/+$", "") + "/pedido/" + nota.getPedido().getId() + "/nota-fiscal/danfe";
		}
		return new EmailPedidoTemplate.DanfeResumo(ligado, homologacao, fiscal.simulado(), fiscal.cnpjEmitente(), true,
				nota.getNumero(), nota.getSerie(), nota.getChaveAcesso(), url, nota.getAutorizadaEmFormatado());
	}

	private static String destinoDe(Pedido pedido) {
		var u = pedido.getUsuario();
		if (u == null) return null;
		String destino = u.getEmail() == null || u.getEmail().isBlank() ? u.getUsername() : u.getEmail();
		return destino == null || !destino.contains("@") ? null : destino;
	}

	/** Monta a mensagem do pedido para a etapa (vazio se a etapa não gera e-mail ou o cliente não tem e-mail). */
	Optional<MensagemEmail> montar(Pedido pedido, StatusPedido status) {
		String destino = destinoDe(pedido);
		if (destino == null) return Optional.empty();
		NotaFiscal nota = pedido.getId() == null ? null : notas.findByPedidoId(pedido.getId()).orElse(null);
		return EmailPedidoTemplate.montar(pedido, status, destino, urlBase, danfeDe(nota));
	}
}
