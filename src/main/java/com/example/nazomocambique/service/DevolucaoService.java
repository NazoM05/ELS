package com.example.nazomocambique.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.HistoricoPedido;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.SolicitacaoDevolucao;
import com.example.nazomocambique.model.SolicitacaoDevolucao.Tipo;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.repository.SolicitacaoDevolucaoRepository;

/**
 * Trocas e devoluções pedidas pelo cliente. Só pedido ENTREGUE, dentro do prazo do tipo (contado da data em que o
 * pedido foi marcado como entregue) e uma solicitação em andamento por vez. A equipe aprova, recusa ou conclui no
 * painel; o reembolso continua sendo feito cancelando o pedido (que devolve o estoque e pede o estorno).
 */
@Service
public class DevolucaoService {

	public static final int MAX_MOTIVO = 500;
	private static final Set<String> EM_ANDAMENTO = Set.of(SolicitacaoDevolucao.ABERTA, SolicitacaoDevolucao.APROVADA);

	public static class DevolucaoException extends RuntimeException {
		public DevolucaoException(String mensagem) {
			super(mensagem);
		}
	}

	/** Tipo que o cliente ainda pode pedir e até quando. */
	public record OpcaoDevolucao(String tipo, String rotulo, LocalDate ate) {
		public String getAteFormatado() {
			return ate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
		}
	}

	private final PedidoRepository pedidoRepository;
	private final SolicitacaoDevolucaoRepository repository;

	public DevolucaoService(PedidoRepository pedidoRepository, SolicitacaoDevolucaoRepository repository) {
		this.pedidoRepository = pedidoRepository;
		this.repository = repository;
	}

	/** Momento em que o pedido foi marcado como entregue (última vez); null se nunca foi. */
	static LocalDateTime entregueEm(Pedido p) {
		return p.getHistorico().stream().filter(h -> h.getStatus() == StatusPedido.ENTREGUE)
				.map(HistoricoPedido::getCriadoEm).filter(d -> d != null).max(Comparator.naturalOrder()).orElse(null);
	}

	/** Tipos que ainda estão no prazo (lista vazia: pedido não entregue, fora de prazo ou já há solicitação em andamento). */
	@Transactional(readOnly = true)
	public List<OpcaoDevolucao> opcoes(Long pedidoId, Long usuarioId) {
		Pedido p = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId).orElse(null);
		if (p == null || p.getStatus() != StatusPedido.ENTREGUE || repository.existsByPedidoIdAndStatusIn(pedidoId, EM_ANDAMENTO)) {
			return List.of();
		}
		return opcoesNoPrazo(entregueEm(p), LocalDateTime.now());
	}

	static List<OpcaoDevolucao> opcoesNoPrazo(LocalDateTime entrega, LocalDateTime agora) {
		List<OpcaoDevolucao> lista = new ArrayList<>();
		if (entrega == null) return lista;
		for (Tipo t : Tipo.values()) {
			LocalDate ate = entrega.toLocalDate().plusDays(t.getPrazoDias());
			if (!agora.toLocalDate().isAfter(ate)) lista.add(new OpcaoDevolucao(t.name(), t.getRotulo(), ate));
		}
		return lista;
	}

	@Transactional(readOnly = true)
	public List<SolicitacaoDevolucao> doPedido(Long pedidoId) {
		return repository.findAllByPedidoIdOrderByCriadaEmDesc(pedidoId);
	}

	@Transactional(readOnly = true)
	public List<SolicitacaoDevolucao> emAndamento() {
		return repository.findAllByStatusInOrderByCriadaEmAsc(EM_ANDAMENTO);
	}

	@Transactional
	public SolicitacaoDevolucao solicitar(Long pedidoId, Long usuarioId, String tipo, String motivo) {
		Pedido p = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
				.orElseThrow(() -> new DevolucaoException("Pedido não encontrado."));
		String texto = motivo == null ? "" : motivo.trim();
		if (texto.length() < 10) {
			throw new DevolucaoException("Conte em poucas palavras o que aconteceu (pelo menos 10 letras).");
		}
		if (texto.length() > MAX_MOTIVO) {
			throw new DevolucaoException("O motivo pode ter até " + MAX_MOTIVO + " caracteres.");
		}
		if (p.getStatus() != StatusPedido.ENTREGUE) {
			throw new DevolucaoException("A troca ou devolução pode ser pedida depois que o pedido for entregue.");
		}
		if (repository.existsByPedidoIdAndStatusIn(pedidoId, EM_ANDAMENTO)) {
			throw new DevolucaoException("Este pedido já tem uma solicitação em andamento.");
		}
		OpcaoDevolucao opcao = opcoesNoPrazo(entregueEm(p), LocalDateTime.now()).stream()
				.filter(o -> o.tipo().equals(tipo)).findFirst()
				.orElseThrow(() -> new DevolucaoException("O prazo para este tipo de solicitação já passou ou o tipo é inválido."));
		SolicitacaoDevolucao s = new SolicitacaoDevolucao();
		s.setPedido(p);
		s.setTipo(opcao.tipo());
		s.setMotivo(texto);
		repository.save(s);
		p.registrarAlteracao(p.getStatus(), p.getStatus(), false, null, null, "Cliente", null,
				"Cliente pediu: " + opcao.rotulo() + ".");
		pedidoRepository.save(p);
		return s;
	}

	/** A equipe aprova, recusa ou conclui. Recusar exige explicação. */
	@Transactional
	public void responder(String codigoPedido, Long solicitacaoId, String novoStatus, String resposta, String responsavel) {
		Pedido p = pedidoRepository.findByCodigo(CodigoPedido.normalizar(codigoPedido))
				.orElseThrow(() -> new DevolucaoException("Pedido não encontrado."));
		SolicitacaoDevolucao s = repository.findByIdAndPedidoId(solicitacaoId, p.getId())
				.orElseThrow(() -> new DevolucaoException("Solicitação não encontrada."));
		if (!Set.of(SolicitacaoDevolucao.APROVADA, SolicitacaoDevolucao.RECUSADA, SolicitacaoDevolucao.CONCLUIDA).contains(novoStatus)) {
			throw new DevolucaoException("Escolha aprovar, recusar ou concluir.");
		}
		if (!s.isAberta()) {
			throw new DevolucaoException("Esta solicitação já foi encerrada.");
		}
		String texto = resposta == null ? "" : resposta.trim();
		if (texto.length() > MAX_MOTIVO) {
			throw new DevolucaoException("A resposta pode ter até " + MAX_MOTIVO + " caracteres.");
		}
		if (SolicitacaoDevolucao.RECUSADA.equals(novoStatus) && texto.isEmpty()) {
			throw new DevolucaoException("Explique ao cliente o motivo da recusa.");
		}
		s.setStatus(novoStatus);
		s.setResposta(texto.isEmpty() ? s.getResposta() : texto);
		s.setAtualizadaEm(LocalDateTime.now());
		repository.save(s);
		String quem = responsavel == null || responsavel.isBlank() ? "Equipe" : responsavel.trim();
		p.registrarAlteracao(p.getStatus(), p.getStatus(), false, null, null, quem.length() > 80 ? quem.substring(0, 80) : quem,
				null, "Solicitação de " + s.getTipoRotulo().toLowerCase() + ": " + s.getStatusRotulo().toLowerCase() + ".");
		pedidoRepository.save(p);
	}

	/** Dias corridos desde a entrega (para a tela do admin). */
	public static long diasDesdeEntrega(Pedido p) {
		LocalDateTime e = entregueEm(p);
		return e == null ? -1 : ChronoUnit.DAYS.between(e.toLocalDate(), LocalDate.now());
	}
}
