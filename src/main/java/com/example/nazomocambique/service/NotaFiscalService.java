package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.ItemPedido;
import com.example.nazomocambique.model.NotaFiscal;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusNotaFiscal;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.NotaFiscalRepository;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.service.EmissorNotaFiscal.Resultado;
import com.example.nazomocambique.service.FocusNfeClient.SemRespostaException;

/**
 * Nota fiscal (NF-e) dos pedidos. Emissão sempre manual (botão no pedido, só ADMIN): nota fiscal tem efeito legal,
 * então nada é emitido sozinho. As chamadas HTTP ficam FORA das transações do banco; a linha da nota é gravada antes
 * (como PENDENTE, única por pedido), então dois cliques não emitem duas notas. Dado fiscal nunca é inventado.
 */
@Service
public class NotaFiscalService {

	private static final Logger log = LoggerFactory.getLogger(NotaFiscalService.class);
	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
	/** Se o provedor não conhece a referência depois disso, a nota não chegou a ele e pode ser reenviada. */
	private static final long MINUTOS_ATE_CONSIDERAR_PERDIDA = 5;

	private final FiscalProperties props;
	private final EmissorNotaFiscal emissor;
	private final PedidoRepository pedidoRepository;
	private final NotaFiscalRepository notaRepository;
	private final TransactionTemplate tx;
	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private org.springframework.context.ApplicationEventPublisher eventos;

	public NotaFiscalService(FiscalProperties props, EmissorNotaFiscal emissor, PedidoRepository pedidoRepository,
			NotaFiscalRepository notaRepository, PlatformTransactionManager transactionManager) {
		this.props = props;
		this.emissor = emissor;
		this.pedidoRepository = pedidoRepository;
		this.notaRepository = notaRepository;
		this.tx = new TransactionTemplate(transactionManager);
	}

	/** O que a tela do pedido precisa saber. "bloqueio" explica por que não dá para emitir (null = pode). */
	public record Situacao(boolean ligado, boolean homologacao, NotaFiscal nota, String bloqueio, boolean podeCancelar) {
		public boolean podeEmitir() {
			return bloqueio == null;
		}
	}

	// ---------------------------------------------------------------- consulta

	@Transactional(readOnly = true)
	public Situacao situacao(String codigo) {
		Optional<Pedido> pedido = pedidoRepository.findByCodigo(CodigoPedido.normalizar(codigo));
		if (pedido.isEmpty()) {
			return new Situacao(props.enabled(), props.homologacao(), null, "Pedido não encontrado.", false);
		}
		Pedido p = pedido.get();
		NotaFiscal nota = notaRepository.findByPedidoId(p.getId()).orElse(null);
		return new Situacao(props.enabled(), props.homologacao(), nota, motivoBloqueio(p, nota),
				nota != null && nota.getStatus() == StatusNotaFiscal.AUTORIZADA);
	}

	/** Nota do pedido, só se for do cliente informado (tela "meu pedido"). */
	@Transactional(readOnly = true)
	public Optional<NotaFiscal> doCliente(Long pedidoId, Long usuarioId) {
		return notaRepository.buscarDoCliente(pedidoId, usuarioId).filter(NotaFiscal::isAutorizada);
	}

	@Transactional(readOnly = true)
	public Optional<NotaFiscal> doPedido(String codigo) {
		return notaRepository.buscarPorCodigoPedido(CodigoPedido.normalizar(codigo));
	}

	/** O que a DANFE SIMULADA (página da loja) mostra. Montado dentro da transação: a página não toca no banco. */
	public record NotaSimulada(String numero, String serie, String chave, String autorizadaEm, String cancelada,
			String codigoPedido, String destinatario, String cpf, String endereco, String pagamento, List<Linha> itens,
			java.math.BigDecimal frete, java.math.BigDecimal total, String emitente, String cnpj) {
		public record Linha(int numero, String descricao, int quantidade, java.math.BigDecimal unitario, java.math.BigDecimal total) {
		}
	}

	@Transactional(readOnly = true)
	public Optional<NotaSimulada> simuladaDoCliente(Long pedidoId, Long usuarioId) {
		return notaRepository.buscarDoCliente(pedidoId, usuarioId).filter(n -> n.getStatus() == StatusNotaFiscal.AUTORIZADA)
				.flatMap(this::simulada);
	}

	@Transactional(readOnly = true)
	public Optional<NotaSimulada> simuladaDoPedido(String codigo) {
		return notaRepository.buscarPorCodigoPedido(CodigoPedido.normalizar(codigo)).flatMap(this::simulada);
	}

	private Optional<NotaSimulada> simulada(NotaFiscal n) {
		if (!EmissorSimulado.DANFE_SIMULADA.equals(n.getUrlDanfe()) || n.getStatus() == StatusNotaFiscal.PENDENTE
				|| n.getStatus() == StatusNotaFiscal.REJEITADA) {
			return Optional.empty();
		}
		Pedido p = n.getPedido();
		int[] ordem = { 0 };
		List<NotaSimulada.Linha> itens = p.getItens().stream().map(i -> new NotaSimulada.Linha(++ordem[0],
				i.getNomeProduto() + (i.getTamanho() == null || i.getTamanho().isBlank() ? "" : " - Tam. " + i.getTamanho()),
				i.getQuantidade(), i.getPrecoUnitario(), i.getTotal())).toList();
		String endereco = String.join(", ", java.util.stream.Stream.of(p.getEndereco(), p.getNumero(), p.getComplemento(),
				p.getBairro(), p.getCidade() == null ? null : p.getCidade() + "/" + p.getUf(), p.getCep())
				.filter(x -> x != null && !x.isBlank()).toList());
		return Optional.of(new NotaSimulada(n.getNumero(), n.getSerie(), EmailPedidoTemplate.chaveEmGrupos(n.getChaveAcesso()), n.getAutorizadaEmFormatado(),
				n.getCanceladaEmFormatado(), p.getCodigo(), p.getNomeDestinatario(), mascararCpf(p.getCpfParaCobranca()),
				endereco, p.getFormaPagamento() == null ? "" : p.getFormaPagamento().getRotulo(), itens, p.getFrete(),
				p.getTotal(), "Estilo London Store", props.cnpjEmitente()));
	}

	/** 12345678901 -> ***.456.789-** (a página da nota não mostra o CPF inteiro). */
	static String mascararCpf(String cpf) {
		String d = cpf == null ? "" : cpf.replaceAll("\\D", "");
		return d.length() == 11 ? "***." + d.substring(3, 6) + "." + d.substring(6, 9) + "-**" : "";
	}

	/** Por que não dá para emitir agora; null quando já pode. Chamar dentro de transação (lê o cliente do pedido). */
	String motivoBloqueio(Pedido p, NotaFiscal nota) {
		if (nota != null) {
			switch (nota.getStatus()) {
				case AUTORIZADA -> { return "A nota deste pedido já foi autorizada."; }
				case PENDENTE, PROCESSANDO -> { return "A nota está em andamento: atualize a situação."; }
				case CANCELADA -> { return "A nota deste pedido foi cancelada. Uma nova emissão deve ser orientada pelo contador."; }
				case REJEITADA -> { /* pode reenviar depois de corrigir o problema */ }
			}
		}
		if (!props.enabled()) {
			return "A emissão de nota fiscal está desligada neste ambiente (fiscal.enabled).";
		}
		if (!p.isPagamentoConfirmado()) {
			return "Só é possível emitir a nota depois da confirmação do pagamento.";
		}
		List<String> problemas = NfePayloadBuilder.problemas(dadosDe(p), props);
		return problemas.isEmpty() ? null : String.join(" ", problemas);
	}

	// ---------------------------------------------------------------- emissão

	private record Preparo(Long notaId, String referencia, Map<String, Object> payload) {
	}

    /**
     * Emissão automática acionada após a confirmação efetiva do pagamento.
     * Não lança erro para o fluxo de pagamento; exceções são registradas pelo chamador.
     */
    public Optional<NotaFiscal> emitirAutomaticamente(String codigo) {
        if (!props.configurado()) {
            log.info("Emissão automática ignorada para {}: integração fiscal não configurada.", codigo);
            return Optional.empty();
        }
        String cod = CodigoPedido.normalizar(codigo);
        Situacao situacao = tx.execute(st -> situacao(cod));
        if (situacao.nota() != null && situacao.nota().getStatus() != StatusNotaFiscal.REJEITADA) {
            return Optional.of(situacao.nota());
        }
        if (!situacao.podeEmitir()) {
            log.warn("NF-e automática não emitida para {}: {}", cod, situacao.bloqueio());
            return Optional.empty();
        }
        return Optional.of(emitir(cod, "Sistema", null));
    }

	/** Envia o pedido para autorização. O resultado costuma ser "Aguardando a SEFAZ": confirme com atualizar(). */
	public NotaFiscal emitir(String codigo, String responsavel, String login) {
		String cod = CodigoPedido.normalizar(codigo);
		Preparo prep = tx.execute(st -> preparar(cod));

		Resultado resultado;
		try {
			resultado = emissor.emitir(prep.referencia(), prep.payload());
		} catch (SemRespostaException e) {
			// Estado incerto: continua PENDENTE; a sincronização descobre se o provedor recebeu.
			tx.executeWithoutResult(st -> notaRepository.findById(prep.notaId()).ifPresent(n -> {
				n.setMensagem(limitar(e.getMessage(), 500));
				notaRepository.save(n);
			}));
			throw e;
		} catch (NotaFiscalException e) {
			tx.executeWithoutResult(st -> notaRepository.findById(prep.notaId()).ifPresent(n -> {
				n.setStatus(StatusNotaFiscal.REJEITADA);
				n.setMensagem(limitar(e.getMessage(), 500));
				notaRepository.save(n);
				historico(n.getPedido(), responsavel, login, "Nota fiscal recusada pelo provedor: " + limitar(e.getMessage(), 200));
			}));
			throw e;
		}
		return tx.execute(st -> aplicar(prep.notaId(), resultado, responsavel, login, "Nota fiscal enviada para autorização"));
	}

	private Preparo preparar(String codigo) {
		Pedido p = pedidoRepository.buscarParaAtualizar(codigo)
				.orElseThrow(() -> new NotaFiscalException("Pedido não encontrado."));
		NotaFiscal nota = notaRepository.findByPedidoId(p.getId()).orElse(null);
		String bloqueio = motivoBloqueio(p, nota);
		if (bloqueio != null) {
			throw new NotaFiscalException(bloqueio);
		}
		if (nota == null) {
			nota = new NotaFiscal();
			nota.setPedido(p);
			nota.setReferencia("NF-" + p.getCodigo());
		}
		nota.setStatus(StatusNotaFiscal.PENDENTE);
		nota.setMensagem(null);
		nota = notaRepository.saveAndFlush(nota);
		return new Preparo(nota.getId(), nota.getReferencia(), NfePayloadBuilder.montar(dadosDe(p), props));
	}

	// ---------------------------------------------------------------- atualizar / cancelar

	/** Consulta o provedor e atualiza a nota (botão "Atualizar situação" e tarefa agendada). */
	public NotaFiscal atualizar(String codigo, String responsavel, String login) {
		NotaFiscal nota = notaRepository.buscarPorCodigoPedido(CodigoPedido.normalizar(codigo))
				.orElseThrow(() -> new NotaFiscalException("Este pedido ainda não tem nota fiscal."));
		return atualizarNota(nota.getId(), nota.getReferencia(), responsavel, login);
	}

	private NotaFiscal atualizarNota(Long id, String referencia, String responsavel, String login) {
		Optional<Resultado> consulta = emissor.consultar(referencia);
		return tx.execute(st -> {
			NotaFiscal n = notaRepository.findById(id).orElseThrow();
			if (consulta.isPresent()) {
				return aplicar(id, consulta.get(), responsavel, login, "Situação da nota fiscal atualizada");
			}
			boolean antiga = n.getCriadoEm() != null
					&& n.getCriadoEm().isBefore(LocalDateTime.now().minusMinutes(MINUTOS_ATE_CONSIDERAR_PERDIDA));
			if (n.getStatus().isEmAndamento() && antiga) {
				n.setStatus(StatusNotaFiscal.REJEITADA);
				n.setMensagem("O provedor fiscal não recebeu esta nota. Corrija o que for preciso e emita de novo.");
				historico(n.getPedido(), responsavel, login, n.getMensagem());
				return notaRepository.save(n);
			}
			if (n.getStatus().isEmAndamento()) {
				throw new NotaFiscalException("O provedor ainda não conhece esta nota. Aguarde alguns minutos e atualize de novo.");
			}
			return n;
		});
	}

	/** Cancela uma nota autorizada (a SEFAZ limita o prazo; a justificativa precisa de 15 a 255 caracteres). */
	public NotaFiscal cancelar(String codigo, String justificativa, String responsavel, String login) {
		String j = justificativa == null ? "" : justificativa.trim();
		if (j.length() < 15 || j.length() > 255) {
			throw new NotaFiscalException("A justificativa do cancelamento precisa ter de 15 a 255 caracteres.");
		}
		NotaFiscal nota = notaRepository.buscarPorCodigoPedido(CodigoPedido.normalizar(codigo))
				.orElseThrow(() -> new NotaFiscalException("Este pedido ainda não tem nota fiscal."));
		if (nota.getStatus() != StatusNotaFiscal.AUTORIZADA) {
			throw new NotaFiscalException("Só é possível cancelar uma nota autorizada.");
		}
		Resultado r = emissor.cancelar(nota.getReferencia(), j);
		if (r.status() != StatusNotaFiscal.CANCELADA) {
			throw new NotaFiscalException("A SEFAZ não cancelou a nota: " + (r.mensagem().isEmpty() ? "confira o prazo de cancelamento." : r.mensagem()));
		}
		return tx.execute(st -> {
			NotaFiscal n = notaRepository.findById(nota.getId()).orElseThrow();
			n.setJustificativaCancelamento(j);
			return aplicar(n.getId(), r, responsavel, login, "Nota fiscal cancelada. Justificativa: " + limitar(j, 150));
		});
	}

	/** Rede de segurança: consulta as notas em andamento (últimos 7 dias) até o provedor responder. */
	public int sincronizarPendentes() {
		if (!props.configurado()) {
			return 0;
		}
		List<NotaFiscal> pendentes = tx.execute(st -> notaRepository.findAllByStatusInAndCriadoEmAfter(
				List.of(StatusNotaFiscal.PENDENTE, StatusNotaFiscal.PROCESSANDO), LocalDateTime.now().minusDays(7)));
		int n = 0;
		for (NotaFiscal nota : pendentes == null ? List.<NotaFiscal>of() : pendentes) {
			try {
				atualizarNota(nota.getId(), nota.getReferencia(), "Sistema", null);
				n++;
			} catch (RuntimeException e) {
				log.warn("Não foi possível sincronizar a nota {}: {}", nota.getReferencia(), e.getMessage());
			}
		}
		return n;
	}

	// ---------------------------------------------------------------- apoio

	/** Grava o resultado do provedor na nota; só escreve no histórico do pedido quando a situação muda. */
	private NotaFiscal aplicar(Long notaId, Resultado r, String responsavel, String login, String textoHistorico) {
		NotaFiscal n = notaRepository.findById(notaId).orElseThrow();
		StatusNotaFiscal antes = n.getStatus();
		n.setStatus(r.status());
		if (!r.numero().isEmpty()) n.setNumero(limitar(r.numero(), 20));
		if (!r.serie().isEmpty()) n.setSerie(limitar(r.serie(), 10));
		if (!r.chaveAcesso().isEmpty()) n.setChaveAcesso(limitar(r.chaveAcesso(), 60));
		if (!r.urlDanfe().isEmpty()) n.setUrlDanfe(limitar(r.urlDanfe(), 500));
		if (!r.urlXml().isEmpty()) n.setUrlXml(limitar(r.urlXml(), 500));
		n.setMensagem(r.mensagem().isEmpty() ? null : limitar(r.mensagem(), 500));
		if (r.status() == StatusNotaFiscal.AUTORIZADA && n.getAutorizadaEm() == null) {
			n.setAutorizadaEm(LocalDateTime.now());
			// O e-mail só sai depois do commit (e uma única vez: autorizadaEm só é preenchida na primeira autorização)
			if (eventos != null) eventos.publishEvent(new NotaFiscalAutorizadaEvent(n.getPedido().getId()));
		}
		if (r.status() == StatusNotaFiscal.CANCELADA && n.getCanceladaEm() == null) {
			n.setCanceladaEm(LocalDateTime.now());
		}
		if (antes != r.status() || antes == StatusNotaFiscal.PENDENTE) {
			String numero = n.getNumero() == null ? "" : " nº " + n.getNumero();
			historico(n.getPedido(), responsavel, login, textoHistorico + " (" + r.status().getRotulo() + numero + ").");
		}
		return notaRepository.save(n);
	}

	private static void historico(Pedido p, String responsavel, String login, String texto) {
		String quem = responsavel == null || responsavel.isBlank() ? "Equipe" : responsavel.trim();
		p.registrarAlteracao(p.getStatus(), p.getStatus(), false, null, null, limitar(quem, 80),
				login == null || login.isBlank() ? null : limitar(login, 120), limitar(texto, 300));
	}

	/** Extrai do pedido o que a nota precisa. Chamar dentro de transação (carrega o cliente e os produtos). */
	DadosNota dadosDe(Pedido p) {
		Usuario u = p.getUsuario();
		List<DadosNota.Item> itens = p.getItens().stream().map(NotaFiscalService::itemDe).toList();
		return new DadosNota("NF-" + p.getCodigo(), OffsetDateTime.now(FUSO), p.getNomeDestinatario(), p.getCpfParaCobranca(),
				p.getTelefone(), u.getEmail(), p.getCep(), p.getEndereco(), p.getNumero(), p.getComplemento(),
				p.getBairro(), p.getCidade(), p.getUf(), itens, p.getFrete(), p.getTotal(),
				p.getCashbackUsado() == null ? java.math.BigDecimal.ZERO : p.getCashbackUsado(), p.getFormaPagamento(),
				p.getDescontoCupomOuZero());
	}

	private static DadosNota.Item itemDe(ItemPedido i) {
		boolean temProduto = i.getProduto() != null;
		return new DadosNota.Item(temProduto ? "P" + i.getProduto().getId() : "I" + i.getId(),
				i.getNomeProduto() + " - Tam. " + i.getTamanho(),
				temProduto && i.getProduto().getCategoria() != null ? i.getProduto().getCategoria().name() : null,
				i.getQuantidade(), i.getPrecoUnitario());
	}

	private static String limitar(String s, int max) {
		return s == null ? "" : (s.length() > max ? s.substring(0, max) : s);
	}
}
