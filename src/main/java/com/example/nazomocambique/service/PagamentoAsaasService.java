package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.nazomocambique.config.AsaasProperties;
import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.FormaPagamento;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.service.GatewayPagamento.Pagamento;
import com.example.nazomocambique.service.GatewayPagamento.Pix;
import com.example.nazomocambique.service.GatewayPagamento.SolicitacaoPix;
import com.example.nazomocambique.service.GatewayPagamento.SolicitacaoCobranca;
import com.example.nazomocambique.service.GatewayPagamento.SolicitacaoCartao;
import com.example.nazomocambique.service.GatewayPagamento.Cobranca;

/**
 * Pagamentos Pix, cartão e boleto pelo Asaas. Webhooks nunca são usados como prova isolada: o serviço consulta
 * a API do gateway antes de confirmar o pedido e liberar as próximas etapas.
 * As chamadas HTTP ficam fora das transações do banco.
 */
@Service
public class PagamentoAsaasService {

	private static final Logger log = LoggerFactory.getLogger(PagamentoAsaasService.class);
	private static final String RESPONSAVEL = "Asaas";
	private static final String APROVADO = "RECEIVED";
	/** Intervalo mínimo entre duas consultas ao Asaas para o mesmo pedido (evita estourar o limite de requisições). */
	private static final long INTERVALO_MIN_CONSULTA_MS = 15_000;
	private static final int MAX_PEDIDOS_NO_CONTROLE = 2_000;

	private final AsaasProperties props;
	private final GatewayPagamento gateway;
	private final PedidoRepository pedidoRepository;
	private final TransactionTemplate tx;
	private final Map<Long, Long> ultimaConsulta = new ConcurrentHashMap<>();
	private final java.util.concurrent.atomic.AtomicLong ciclosSincronizacao = new java.util.concurrent.atomic.AtomicLong();
	static final int CICLOS_JANELA_LONGA = 15;
    private final Environment environment;
	@Autowired(required = false) private CarteiraService carteiraService;
	@Autowired(required = false) private NotaFiscalService notaFiscalService;
	@Autowired(required = false) private org.springframework.context.ApplicationEventPublisher eventos;
	@Autowired(required = false) private com.example.nazomocambique.repository.CartaoSalvoRepository cartaoSalvoRepository;
	@Autowired(required = false) private RecursosService recursosService;

	public PagamentoAsaasService(AsaasProperties props, @Qualifier("asaasClient") GatewayPagamento gateway,
			PedidoRepository pedidoRepository, PlatformTransactionManager transactionManager, Environment environment) {
		this.props = props;
		this.gateway = gateway;
		this.pedidoRepository = pedidoRepository;
		this.tx = new TransactionTemplate(transactionManager);
		this.environment = environment;
	}

	/** Asaas ligado e com credenciais: só então o checkout tenta cobrar. */
	public boolean disponivel() {
		return props.configurado();
	}

	// ---------------------------------------------------------------- gerar o Pix

	/**
	 * Gera o Pix do pedido (só do dono, só se aguardando pagamento e escolhido Pix). Se já existe um Pix
	 * ainda válido, não cria outro.
	 */
	public void gerarPix(Long pedidoId, Long usuarioId) {
		if (!disponivel()) {
			throw new PagamentoIndisponivelException("O pagamento online não está disponível no momento.");
		}
		SolicitacaoPix solicitacao = tx.execute(status -> preparar(pedidoId, usuarioId));
		if (solicitacao == null) {
			return; // já tem um Pix válido
		}
		Pix pix = gateway.criarPix(solicitacao);
		tx.executeWithoutResult(status -> gravar(pedidoId, pix));
	}

	/** Gera fatura hospedada para cartão ou boleto. Os dados sensíveis do cartão são digitados somente no Asaas. */
	public void gerarCobrancaHospedada(Long pedidoId, Long usuarioId) {
		if (!disponivel()) throw new PagamentoIndisponivelException("O pagamento online não está disponível no momento.");
		SolicitacaoCobranca solicitacao = tx.execute(status -> prepararCobranca(pedidoId, usuarioId));
		if (solicitacao == null) return;
		Cobranca cobranca = gateway.criarCobrancaHospedada(solicitacao);
		tx.executeWithoutResult(status -> gravarCobranca(pedidoId, cobranca, solicitacao.billingType()));
	}

	/**
	 * Paga o pedido com os dados de cartão digitados no checkout, direto na API do Asaas (sem página hospedada).
	 * O pedido precisa estar aguardando pagamento e ter sido feito com cartão. Cartão recusado não altera o pedido:
	 * ele segue aguardando e o cliente pode tentar de novo. Os dados do cartão nunca são gravados nem logados.
	 *
	 * @return true se o pedido ficou pago (cartão aprovado e confirmado); false se o Asaas ainda está analisando
	 * @throws CartaoRecusadoException se o cartão não foi aprovado
	 * @throws PagamentoIndisponivelException se o Asaas não respondeu ou os dados do pedido não permitem cobrar
	 */
	public boolean pagarComCartao(Long pedidoId, Long usuarioId, DadosCartao cartao, String ip) {
		return pagarComCartao(pedidoId, usuarioId, cartao, ip, 1);
	}

	/**
	 * Mesmo que {@link #pagarComCartao(Long, Long, DadosCartao, String)}, em {@code parcelas} vezes. As opções (e os
	 * juros acima das parcelas sem juros) saem de {@link Recursos#opcoesParcelamento}; vezes fora da lista são recusadas.
	 */
	public boolean pagarComCartao(Long pedidoId, Long usuarioId, DadosCartao cartao, String ip, int parcelas) {
		if (!disponivel()) throw new PagamentoIndisponivelException("O pagamento online não está disponível no momento.");
		SolicitacaoCartao solicitacao = tx.execute(status -> prepararCartao(pedidoId, usuarioId, cartao, ip, parcelas));
		if (solicitacao == null) return true; // já estava pago
		Pagamento pagamento = gateway.pagarComCartao(solicitacao);
		tx.executeWithoutResult(status -> gravarCartao(pedidoId, pagamento));
		// Confirma pela mesma regra do webhook (consulta a cobrança, confere valor e referência, cashback uma vez).
		// Se essa consulta falhar, o cartão já foi cobrado: o webhook ou a tarefa agendada confirmam depois.
		consultarSemFalhar(pagamento.id());
		return Boolean.TRUE.equals(tx.execute(status -> pedidoRepository.findById(pedidoId)
				.map(p -> p.getStatus() == StatusPedido.PAGO).orElse(false)));
	}

	private SolicitacaoCartao prepararCartao(Long pedidoId, Long usuarioId, DadosCartao cartao, String ip, int parcelas) {
		Pedido pedido = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
			.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		if (pedido.getFormaPagamento() != FormaPagamento.CARTAO)
			throw new PagamentoIndisponivelException("Este pedido não foi feito com cartão.");
		if (pedido.getStatus() == StatusPedido.PAGO) return null;
		if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO)
			throw new PagamentoIndisponivelException("Este pedido não está aguardando pagamento.");
		if (cartao == null || !cartao.validar().isEmpty())
			throw new PagamentoIndisponivelException("Confira os dados do cartão e tente novamente.");
		Pagador pagador = pagadorDoPedido(pedido);
		GatewayPagamento.Parcelamento parcelamento = planoDoPedido(pedido, parcelas);
		return new SolicitacaoCartao(pagador.cobranca(), cartao, pagador.email(), pagador.cpf(), pedido.getCep(), pedido.getNumero(),
			pedido.getComplemento(), pedido.getTelefone(), ip == null || ip.isBlank() ? "127.0.0.1" : ip, parcelamento);
	}

	/** Dados do comprador e da cobrança de cartão do pedido (compartilhado entre cartão digitado e cartão salvo). */
	private record Pagador(SolicitacaoCobranca cobranca, String email, String cpf) {
	}

	private Pagador pagadorDoPedido(Pedido pedido) {
		Usuario usuario = pedido.getUsuario();
		String email = usuario.getEmail();
		if (email == null || email.isBlank()) email = usuario.getUsername();
		if (email == null || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$"))
			throw new PagamentoIndisponivelException("Cadastre um e-mail válido na sua conta para pagar com cartão.");
		email = email.trim();
		String cpf = pedido.getCpfParaCobranca() == null ? "" : pedido.getCpfParaCobranca().replaceAll("\\D", "");
		if (cpf.length() != 11 && cpf.length() != 14)
			throw new PagamentoIndisponivelException("Informe um CPF válido para pagar com cartão.");
		String nome = usuario.getNome() == null || usuario.getNome().isBlank() ? pedido.getNomeDestinatario() : usuario.getNome();
		SolicitacaoCobranca cobranca = new SolicitacaoCobranca(pedido.getCodigo(), pedido.getTotal(), descricaoCobranca(pedido),
			email, nome, cpf, pedido.getTelefone(), pedido.getCep(), pedido.getEndereco(), pedido.getNumero(),
			pedido.getComplemento(), pedido.getBairro(), "CREDIT_CARD", java.time.LocalDate.now(ZoneId.of("America/Sao_Paulo")));
		return new Pagador(cobranca, email, cpf);
	}

	// ---------------------------------------------------------------- cartão salvo na carteira

	/**
	 * Paga o pedido com um cartão da carteira do cliente (só o token vai ao Asaas; número e CVV nunca existem aqui).
	 * Mesmas regras de {@link #pagarComCartao}: cartão recusado não altera o pedido, que segue aguardando pagamento.
	 *
	 * @return true se o pedido ficou pago; false se o Asaas ainda está analisando
	 * @throws CartaoRecusadoException se o cartão não foi aprovado
	 * @throws PagamentoIndisponivelException se o Asaas não respondeu ou o cartão/pedido não permitem cobrar
	 */
	public boolean pagarComCartaoSalvo(Long pedidoId, Long usuarioId, Long cartaoId, String ip) {
		return pagarComCartaoSalvo(pedidoId, usuarioId, cartaoId, ip, 1);
	}

	/** Cartão da carteira em {@code parcelas} vezes (mesmas regras do cartão digitado). */
	public boolean pagarComCartaoSalvo(Long pedidoId, Long usuarioId, Long cartaoId, String ip, int parcelas) {
		if (!disponivel()) throw new PagamentoIndisponivelException("O pagamento online não está disponível no momento.");
		GatewayPagamento.SolicitacaoCartaoSalvo solicitacao = tx.execute(status -> prepararCartaoSalvo(pedidoId, usuarioId, cartaoId, ip, parcelas));
		if (solicitacao == null) return true; // já estava pago
		Pagamento pagamento = gateway.pagarComCartaoSalvo(solicitacao);
		tx.executeWithoutResult(status -> gravarCartao(pedidoId, pagamento));
		consultarSemFalhar(pagamento.id());
		return Boolean.TRUE.equals(tx.execute(status -> pedidoRepository.findById(pedidoId)
				.map(p -> p.getStatus() == StatusPedido.PAGO).orElse(false)));
	}

	private GatewayPagamento.SolicitacaoCartaoSalvo prepararCartaoSalvo(Long pedidoId, Long usuarioId, Long cartaoId, String ip, int parcelas) {
		Pedido pedido = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
			.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		if (pedido.getFormaPagamento() != FormaPagamento.CARTAO)
			throw new PagamentoIndisponivelException("Este pedido não foi feito com cartão.");
		if (pedido.getStatus() == StatusPedido.PAGO) return null;
		if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO)
			throw new PagamentoIndisponivelException("Este pedido não está aguardando pagamento.");
		if (cartaoSalvoRepository == null)
			throw new PagamentoIndisponivelException("Cartões salvos não estão disponíveis no momento.");
		// Sempre pelo dono do pedido: o id do cartão vem da tela e nunca é confiado sozinho
		com.example.nazomocambique.model.CartaoSalvo cartao = cartaoSalvoRepository.findByIdAndUsuarioId(cartaoId, usuarioId)
			.orElseThrow(() -> new PagamentoIndisponivelException("Cartão salvo não encontrado. Escolha outro cartão."));
		if (cartao.isVencido())
			throw new PagamentoIndisponivelException("O cartão final " + cartao.getFinalCartao() + " está vencido. Escolha outro cartão.");
		Pagador pagador = pagadorDoPedido(pedido);
		GatewayPagamento.Parcelamento parcelamento = planoDoPedido(pedido, parcelas);
		return new GatewayPagamento.SolicitacaoCartaoSalvo(pagador.cobranca(), usuarioId, cartao.getAsaasToken(),
			ip == null || ip.isBlank() ? "127.0.0.1" : ip, parcelamento);
	}

	/** Configuração atual da loja (parcelas sem juros e juros ao mês). */
	private com.example.nazomocambique.model.Recursos recursos() {
		return recursosService == null ? com.example.nazomocambique.model.Recursos.padrao() : recursosService.obter();
	}

	/**
	 * Confere as vezes pedidas contra as opções da loja para o total do pedido e grava no pedido, ANTES de cobrar,
	 * quantas vezes e quanto vai no cartão: o webhook pode chegar antes da resposta do Asaas e usa isso para conferir
	 * o valor de cada parcela. Devolve null para à vista.
	 */
	private GatewayPagamento.Parcelamento planoDoPedido(Pedido pedido, int parcelas) {
		int vezes = Math.max(1, parcelas);
		if (vezes == 1) {
			pedido.setParcelasCartao(1);
			pedido.setTotalCartao(pedido.getTotal());
			pedidoRepository.save(pedido);
			return null;
		}
		var opcao = recursos().opcoesParcelamento(pedido.getTotal()).stream().filter(o -> o.vezes() == vezes).findFirst()
			.orElseThrow(() -> new PagamentoIndisponivelException("Escolha uma quantidade de parcelas disponível para este valor."));
		pedido.setParcelasCartao(opcao.vezes());
		pedido.setTotalCartao(opcao.total());
		pedidoRepository.save(pedido);
		return opcao.vezes() > 1 ? new GatewayPagamento.Parcelamento(opcao.vezes(), opcao.total()) : null;
	}

	/**
	 * O valor aprovado bate com o pedido? À vista: igual ao total. Parcela de cartão parcelado: igual ao total no
	 * cartão dividido pelas vezes (tolerância de 2 centavos, porque o Asaas acerta o arredondamento numa parcela).
	 */
	static boolean valorConfere(Pagamento pg, Pedido pedido) {
		if (pg.valor() == null || pedido.getTotal() == null) return false;
		if (!pg.parcelado()) return pg.valor().compareTo(pedido.getTotal()) == 0;
		Integer vezes = pedido.getParcelasCartao();
		java.math.BigDecimal total = pedido.getTotalCartao();
		if (vezes == null || vezes < 2 || total == null || total.compareTo(pedido.getTotal()) < 0) return false;
		java.math.BigDecimal esperado = total.divide(java.math.BigDecimal.valueOf(vezes), 2, java.math.RoundingMode.HALF_UP);
		return pg.valor().subtract(esperado).abs().compareTo(new java.math.BigDecimal("0.02")) <= 0;
	}

	private void gravarCartao(Long pedidoId, Pagamento pagamento) {
		Pedido pedido = pedidoRepository.findById(pedidoId)
			.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		boolean aprovado = APROVADO.equals(pagamento.status()) || "CONFIRMED".equals(pagamento.status());
		pedido.setAsaasPaymentId(pagamento.id());
		pedido.setAsaasParcelamentoId(pagamento.parcelado() ? pagamento.parcelamentoId() : null);
		// Aprovado fica "PENDING" até a confirmação (processarNotificacao) virar o pedido para PAGO: a regra de
		// "aviso repetido" ignora pagamentos cujo status já está aprovado no pedido.
		pedido.setAsaasStatus(aprovado ? "PENDING" : pagamento.status());
		pedido.registrarAlteracao(pedido.getStatus(), pedido.getStatus(), false, null, null, RESPONSAVEL, null,
			"Pagamento com cartão enviado ao Asaas (" + pagamento.id() + ")"
				+ (pedido.isParcelado() ? " em " + pedido.getParcelasCartao() + "x, total no cartão " + moeda(pedido.getTotalCartao()) : "") + ".");
		pedidoRepository.save(pedido);
	}

	private SolicitacaoCobranca prepararCobranca(Long pedidoId, Long usuarioId) {
		Pedido pedido = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
				.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO)
			throw new PagamentoIndisponivelException("Este pedido não está aguardando pagamento.");
		if (pedido.getFormaPagamento() != FormaPagamento.CARTAO && pedido.getFormaPagamento() != FormaPagamento.BOLETO)
			throw new PagamentoIndisponivelException("Este pedido não foi feito com cartão ou boleto.");
		if (pedido.getAsaasPaymentId() != null && !pedido.getAsaasPaymentId().isBlank()
				&& ((pedido.getFormaPagamento() == FormaPagamento.CARTAO && pedido.getAsaasInvoiceUrl() != null)
				|| (pedido.getFormaPagamento() == FormaPagamento.BOLETO && pedido.getAsaasBankSlipUrl() != null))) return null;
		Usuario usuario = pedido.getUsuario();
		String email = usuario.getEmail();
		if (email == null || email.isBlank()) email = usuario.getUsername();
		if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) email = null;
		String billing = pedido.getFormaPagamento() == FormaPagamento.CARTAO ? "CREDIT_CARD" : "BOLETO";
		return new SolicitacaoCobranca(pedido.getCodigo(), pedido.getTotal(), descricaoCobranca(pedido),
			email, usuario.getNome() == null ? pedido.getNomeDestinatario() : usuario.getNome(), pedido.getCpfParaCobranca(),
			pedido.getTelefone(), pedido.getCep(), pedido.getEndereco(), pedido.getNumero(), pedido.getComplemento(),
			pedido.getBairro(), billing, java.time.LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3));
	}

	/**
	 * Texto da cobrança. No boleto leva os dados de frete do pedido (subtotal, serviço, prazo, valor do frete e
	 * destino), para o cliente conferir o que está pagando. O Asaas aceita até 500 caracteres.
	 */
	static String descricaoCobranca(Pedido pedido) {
		StringBuilder sb = new StringBuilder("Pedido ").append(pedido.getCodigo());
		if (pedido.getFormaPagamento() == FormaPagamento.BOLETO && pedido.getFrete() != null) {
			sb.append(" | Subtotal ").append(moeda(pedido.getSubtotal()));
			sb.append(" | Frete");
			if (pedido.getServicoFrete() != null && !pedido.getServicoFrete().isBlank()) {
				sb.append(" (").append(pedido.getServicoFrete().trim());
				if (pedido.getPrazoFreteDias() != null) {
					sb.append(", ").append(pedido.getPrazoFreteDias()).append(" dias uteis");
				}
				sb.append(')');
			}
			sb.append(' ').append(pedido.isFreteGratis() ? "gratis" : moeda(pedido.getFrete()));
			sb.append(" | Total ").append(moeda(pedido.getTotal()));
			if (pedido.getCidade() != null && pedido.getUf() != null) {
				sb.append(" | Entrega: ").append(pedido.getCidade().trim()).append('/').append(pedido.getUf().trim());
			}
		}
		return sb.length() > 500 ? sb.substring(0, 500) : sb.toString();
	}

	private static String moeda(java.math.BigDecimal valor) {
		return "R$ " + (valor == null ? "0,00" : valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ','));
	}

	private void gravarCobranca(Long pedidoId, Cobranca cobranca, String billingType) {
		Pedido pedido = pedidoRepository.findById(pedidoId)
				.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		pedido.setAsaasPaymentId(cobranca.paymentId());
		pedido.setAsaasStatus(cobranca.status());
		pedido.setAsaasInvoiceUrl(cobranca.invoiceUrl());
		pedido.setAsaasBankSlipUrl(cobranca.bankSlipUrl());
		pedido.registrarAlteracao(pedido.getStatus(), pedido.getStatus(), false, null, null, RESPONSAVEL, null,
			"Cobrança " + billingType + " gerada no Asaas (" + cobranca.paymentId() + ").");
		pedidoRepository.save(pedido);
	}

	private SolicitacaoPix preparar(Long pedidoId, Long usuarioId) {
		Pedido pedido = pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
				.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		if (pedido.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO) {
			throw new PagamentoIndisponivelException("Este pedido não está aguardando pagamento.");
		}
		if (pedido.getFormaPagamento() != FormaPagamento.PIX) {
			throw new PagamentoIndisponivelException("Este pedido não foi feito com Pix.");
		}
		if (pedido.isPixAtivo()) {
			return null;
		}
		Usuario usuario = pedido.getUsuario();
		String nome = usuario.getNome() == null || usuario.getNome().isBlank() ? pedido.getNomeDestinatario() : usuario.getNome();
		// Compatibilidade: contas antigas podem ainda não ter a coluna email preenchida.
		String email = usuario.getEmail();
		if (email == null || email.isBlank()) {
			String username = usuario.getUsername();
			if (username != null && username.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) {
				email = username;
			}
		}
		// O e-mail é opcional no Asaas (o AsaasClient só o envia se existir): sem e-mail válido, o Pix é gerado mesmo assim.
		if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) {
			email = null;
		} else {
			email = email.trim();
		}
		
		if (Arrays.asList(environment.getActiveProfiles()).contains("dev") && email != null) {
			email = "artoiszap@gmail.com";
		}
		
		return new SolicitacaoPix(pedido.getCodigo(), pedido.getTotal(), "Pedido " + pedido.getCodigo(),
				email, nome, pedido.getCpfParaCobranca(), props.pixExpiracaoMinutos(), UUID.randomUUID().toString());
	}

	private void gravar(Long pedidoId, Pix pix) {
		Pedido pedido = pedidoRepository.findById(pedidoId)
				.orElseThrow(() -> new PagamentoIndisponivelException("Pedido não encontrado."));
		pedido.setAsaasPaymentId(pix.paymentId());
		pedido.setAsaasStatus(pix.status());
		pedido.setPixCopiaECola(pix.copiaECola());
		// A imagem não é guardada: o QR Code é gerado na hora, a partir do Pix Copia e Cola (evita coluna pequena/CLOB e falha do Asaas sem imagem).
		pedido.setPixQrBase64(null);
		pedido.setPixExpiraEm(pix.expiraEm().atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
		pedido.registrarAlteracao(pedido.getStatus(), pedido.getStatus(), false, null, null, RESPONSAVEL, null,
				"Pix gerado (pagamento #" + pix.paymentId() + ").");
		pedidoRepository.save(pedido);
	}

	/**
	 * Solicita reembolso integral ao Asaas para um pedido já cancelado. Se o Asaas não responder, o pedido fica com
	 * estorno SOLICITADO e a tarefa agendada tenta de novo (reprocessarEstornos), com espera crescente e limite.
	 * A exceção continua subindo para quem chamou registrar no histórico.
	 */
	public void estornarPedido(Long pedidoId) {
		Pedido cancelado = tx.execute(status -> pedidoRepository.findById(pedidoId)
				.filter(p -> p.getStatus() == StatusPedido.CANCELADO).orElse(null));
		String paymentId = cancelado == null ? null : cancelado.getAsaasPaymentId();
		if (paymentId == null) {
			return;
		}
		boolean boleto = cancelado.getFormaPagamento() == FormaPagamento.BOLETO;
		Optional<Pagamento> pagamento;
		try {
			pagamento = gateway.consultar(paymentId);
		} catch (RuntimeException e) {
			tx.executeWithoutResult(status -> registrarFalhaEstorno(pedidoId));
			throw e;
		}
		if (pagamento.isEmpty() || !pago(pagamento.get().status())) {
			return; // nada foi cobrado: não há o que devolver
		}
		String linkBoleto;
		try {
			linkBoleto = solicitarEstorno(paymentId, boleto);
		} catch (RuntimeException e) {
			tx.executeWithoutResult(status -> registrarFalhaEstorno(pedidoId));
			throw e;
		}
		tx.executeWithoutResult(status -> pedidoRepository.findById(pedidoId).ifPresent(p -> {
			marcarEstornoSolicitado(p, linkBoleto);
			pedidoRepository.save(p);
		}));
	}

	static final String ESTORNO_SOLICITADO = "SOLICITADO";
	static final String ESTORNO_EM_PROCESSAMENTO = "EM_PROCESSAMENTO";
	static final String ESTORNO_CONFIRMADO = "CONFIRMADO";
	static final String ESTORNO_FALHOU = "FALHOU";
	/** Tentativas automáticas antes de desistir e pedir estorno manual. */
	static final int MAX_TENTATIVAS_ESTORNO = 5;

	private static boolean pago(String status) {
		return APROVADO.equals(status) || "CONFIRMED".equals(status);
	}

	/** Cartão e Pix: o Asaas devolve sozinho. Boleto: abre o reembolso e devolve o link para o comprador informar a conta. */
	private String solicitarEstorno(String paymentId, boolean boleto) {
		if (boleto) {
			return gateway.estornarBoleto(paymentId);
		}
		gateway.estornar(paymentId);
		return null;
	}

	private void marcarEstornoSolicitado(Pedido p, String linkBoleto) {
		marcarEstornoSolicitado(p);
		if (linkBoleto != null) {
			p.setEstornoLinkBoleto(linkBoleto);
			p.registrarAlteracao(p.getStatus(), p.getStatus(), false, null, null, RESPONSAVEL, null,
					"Reembolso do boleto aberto no Asaas: o cliente informa a conta bancária pelo link mostrado no pedido.");
		}
	}

	private void marcarEstornoSolicitado(Pedido p) {
		p.setEstornoStatus(ESTORNO_EM_PROCESSAMENTO);
		p.setEstornoTentativas((p.getEstornoTentativas() == null ? 0 : p.getEstornoTentativas()) + 1);
		p.setEstornoProximaEm(LocalDateTime.now().plusMinutes(30)); // próxima conferência da confirmação
		p.setAsaasStatus("refund_requested");
	}

	/** Conta a falha: agenda nova tentativa (2, 4, 8, 16 min) ou desiste depois do limite. */
	void registrarFalhaEstorno(Long pedidoId) {
		pedidoRepository.findById(pedidoId).ifPresent(p -> {
			aplicarFalhaEstorno(p);
			pedidoRepository.save(p);
		});
	}

	private void aplicarFalhaEstorno(Pedido p) {
		int tentativas = (p.getEstornoTentativas() == null ? 0 : p.getEstornoTentativas()) + 1;
		p.setEstornoTentativas(tentativas);
		if (tentativas >= MAX_TENTATIVAS_ESTORNO) {
			p.setEstornoStatus(ESTORNO_FALHOU);
			p.setEstornoProximaEm(null);
			p.registrarAlteracao(p.getStatus(), p.getStatus(), false, null, null, RESPONSAVEL, null,
					"Estorno não concluído após " + tentativas + " tentativas automáticas. Fazer o estorno manualmente no painel do Asaas.");
			log.warn("Estorno do pedido {} falhou {} vezes; requer ação manual.", p.getCodigo(), tentativas);
		} else {
			p.setEstornoStatus(ESTORNO_SOLICITADO);
			p.setEstornoProximaEm(LocalDateTime.now().plusMinutes(1L << tentativas));
		}
	}

	/**
	 * Tarefa agendada: tenta de novo os estornos SOLICITADOS cuja vez chegou e confere no Asaas os que estão
	 * EM_PROCESSAMENTO (REFUNDED vira CONFIRMADO). Nunca lança exceção.
	 *
	 * @return quantos pedidos foram tratados
	 */
	public int reprocessarEstornos() {
		if (!disponivel()) {
			return 0;
		}
		LocalDateTime agora = LocalDateTime.now();
		List<Long> ids = tx.execute(status -> pedidoRepository
				.findAllByEstornoStatusIn(List.of(ESTORNO_SOLICITADO, ESTORNO_EM_PROCESSAMENTO)).stream()
				.filter(p -> p.getEstornoProximaEm() == null || !p.getEstornoProximaEm().isAfter(agora))
				.map(Pedido::getId).toList());
		int tratados = 0;
		for (Long id : ids == null ? List.<Long>of() : ids) {
			try {
				reprocessarEstorno(id);
				tratados++;
			} catch (RuntimeException e) {
				log.warn("Reprocessamento do estorno do pedido {} não concluído: {}", id, e.getMessage());
			}
		}
		return tratados;
	}

	void reprocessarEstorno(Long pedidoId) {
		Pedido p = tx.execute(status -> pedidoRepository.findById(pedidoId).orElse(null));
		if (p == null || p.getAsaasPaymentId() == null) {
			return;
		}
		String paymentId = p.getAsaasPaymentId();
		if (ESTORNO_SOLICITADO.equals(p.getEstornoStatus())) {
			String linkBoleto;
			try {
				linkBoleto = solicitarEstorno(paymentId, p.getFormaPagamento() == FormaPagamento.BOLETO);
			} catch (RuntimeException e) {
				tx.executeWithoutResult(status -> registrarFalhaEstorno(pedidoId));
				return;
			}
			tx.executeWithoutResult(status -> pedidoRepository.findById(pedidoId).ifPresent(atual -> {
				marcarEstornoSolicitado(atual, linkBoleto);
				atual.registrarAlteracao(atual.getStatus(), atual.getStatus(), false, null, null, RESPONSAVEL, null,
						"Estorno integral solicitado ao Asaas (nova tentativa automática).");
				pedidoRepository.save(atual);
			}));
		} else if (ESTORNO_EM_PROCESSAMENTO.equals(p.getEstornoStatus())) {
			Optional<Pagamento> pg = gateway.consultar(paymentId);
			boolean devolvido = pg.isPresent() && "REFUNDED".equals(pg.get().status());
			tx.executeWithoutResult(status -> pedidoRepository.findById(pedidoId).ifPresent(atual -> {
				if (devolvido) {
					atual.setEstornoStatus(ESTORNO_CONFIRMADO);
					atual.setEstornoProximaEm(null);
					atual.setAsaasStatus("REFUNDED");
					atual.registrarAlteracao(atual.getStatus(), atual.getStatus(), false, null, null, RESPONSAVEL, null,
							"Estorno confirmado pelo Asaas (pagamento #" + paymentId + ").");
				} else {
					atual.setEstornoProximaEm(LocalDateTime.now().plusMinutes(30));
				}
				pedidoRepository.save(atual);
			}));
		}
	}

	// ---------------------------------------------------------------- sincronização (plano B do webhook)

	/**
	 * Confere no Asaas o pagamento de um pedido que ainda aguarda Pix e atualiza o pedido se foi pago. Serve de rede
	 * de segurança quando o webhook não chega (túnel fora do ar, falha de rede). Só consulta pedidos do dono, em
	 * "Aguardando pagamento", com cobrança já criada, no máximo uma vez a cada 15 s por pedido. Nunca lança
	 * exceção: se o Asaas não responder, o pedido segue com o status que já tem no banco.
	 *
	 * @return true se consultou o Asaas nesta chamada
	 */
	public boolean sincronizarPedido(Long pedidoId, Long usuarioId) {
		if (!disponivel()) {
			return false;
		}
		String paymentId = tx.execute(status -> pedidoRepository.findByIdAndUsuarioId(pedidoId, usuarioId)
				.filter(p -> p.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO)
				.map(Pedido::getAsaasPaymentId).orElse(null));
		if (paymentId == null || paymentId.isBlank() || !liberarConsulta(pedidoId)) {
			return false;
		}
		return consultarSemFalhar(paymentId);
	}

	/**
	 * Sincroniza os pedidos com cobrança Asaas pendentes criados nas últimas 24 h (5 dias a cada 15 ciclos) (usado pela tarefa agendada). Para na primeira
	 * falha de comunicação, para não esperar o tempo limite de cada pedido quando o Asaas está fora do ar.
	 *
	 * @return quantos pedidos foram consultados
	 */
	public int sincronizarPendentes() {
		if (!disponivel()) {
			return 0;
		}
		// Últimas 24 h a cada ciclo; até 5 dias (boleto e cartão vencem em 3) só a cada 15 ciclos, para não gastar a
		// cota da API com pedidos abandonados.
		boolean cicloLongo = ciclosSincronizacao.incrementAndGet() % CICLOS_JANELA_LONGA == 0;
		LocalDateTime desde = LocalDateTime.now().minusHours(cicloLongo ? 24 * 5 : 24);
		List<String> ids = tx.execute(status -> pedidoRepository
				.findAllByStatusAndAsaasPaymentIdIsNotNullAndCriadoEmAfter(StatusPedido.AGUARDANDO_PAGAMENTO, desde)
				.stream().map(Pedido::getAsaasPaymentId).toList());
		int consultados = 0;
		for (String paymentId : ids == null ? List.<String>of() : ids) {
			if (!consultarSemFalhar(paymentId)) {
				break;
			}
			consultados++;
		}
		return consultados;
	}

	private boolean consultarSemFalhar(String paymentId) {
		try {
			processarNotificacao(paymentId);
			return true;
		} catch (RuntimeException e) {
			log.warn("Não foi possível sincronizar o pagamento {} com o Asaas: {}", paymentId, e.getMessage());
			return false;
		}
	}

	/** Controle simples por pedido; o mapa é limpo se crescer demais (pedidos antigos nunca mais são consultados). */
	private boolean liberarConsulta(Long pedidoId) {
		long agora = System.currentTimeMillis();
		if (ultimaConsulta.size() > MAX_PEDIDOS_NO_CONTROLE) {
			ultimaConsulta.clear();
		}
		Long anterior = ultimaConsulta.get(pedidoId);
		if (anterior != null && agora - anterior < INTERVALO_MIN_CONSULTA_MS) {
			return false;
		}
		ultimaConsulta.put(pedidoId, agora);
		return true;
	}

	// ---------------------------------------------------------------- webhook

	/**
	 * Chamado pelo webhook: consulta o pagamento na API do Asaas e atualiza o pedido. Pode ser chamado
	 * várias vezes para o mesmo pagamento (o Asaas reenvia avisos): aprovado uma vez, o resto é ignorado.
	 *
	 * @throws PagamentoIndisponivelException se a API não respondeu (o webhook devolve erro e o Asaas tenta de novo)
	 */
	public void processarNotificacao(String paymentId) {
		Optional<Pagamento> pagamento = gateway.consultar(paymentId);
		if (pagamento.isEmpty()) {
			log.info("Notificação do Asaas para o pagamento {}, que a API não conhece. Ignorada.", paymentId);
			return;
		}
		tx.executeWithoutResult(status -> aplicar(pagamento.get()));
        // A emissão fiscal acontece somente depois do commit da confirmação do pagamento.
        // NotaFiscalService valida configuração, dados fiscais e impede duplicidade por pedido.
        emitirNotaFiscalSeElegivel(pagamento.get().referencia());
	}

    private void emitirNotaFiscalSeElegivel(String referencia) {
        if (notaFiscalService == null || referencia == null || referencia.isBlank()) {
            return;
        }
        try {
            notaFiscalService.emitirAutomaticamente(referencia);
        } catch (RuntimeException e) {
            // A falha fiscal não desfaz um pagamento já confirmado. O pedido permanece pago
            // e a equipe pode corrigir os dados e emitir pela tela administrativa.
            log.error("Não foi possível emitir automaticamente a NF-e do pedido {}: {}", referencia, e.getMessage());
        }
	}

	private void aplicar(Pagamento pg) {
		if (pg.referencia() == null || pg.referencia().isBlank()) {
			log.info("Pagamento {} sem referência de pedido. Ignorado.", pg.id());
			return;
		}
		Optional<Pedido> encontrado = pedidoRepository.buscarParaAtualizar(CodigoPedido.normalizar(pg.referencia()));
		if (encontrado.isEmpty()) {
			log.warn("Pagamento {} aponta para o pedido {}, que não existe.", pg.id(), pg.referencia());
			return;
		}
		Pedido pedido = encontrado.get();

		if (!(APROVADO.equals(pg.status()) || "CONFIRMED".equals(pg.status()))) {
			// Pagamento ainda pendente, recusado ou expirado: só guarda a situação do Pix que está em uso
			if (pedido.getAsaasPaymentId() != null && pedido.getAsaasPaymentId().equals(pg.id())) {
				pedido.setAsaasStatus(pg.status());
				pedidoRepository.save(pedido);
			}
			return;
		}
		if (pedido.getAsaasPaymentId() != null && pedido.getAsaasPaymentId().equals(pg.id()) && (APROVADO.equals(pedido.getAsaasStatus()) || "CONFIRMED".equals(pedido.getAsaasStatus()))) {
			return; // aviso repetido: já tratado
		}
		StatusPedido atual = pedido.getStatus();
		// Cartão parcelado: o Asaas avisa uma vez por parcela. As outras parcelas da mesma compra não são pagamento
		// em duplicidade; depois da primeira, nada a fazer (no cancelado, só até o estorno do parcelamento ser pedido).
		boolean parcelaDestaCompra = pg.parcelado() && pg.parcelamentoId().equals(pedido.getAsaasParcelamentoId());
		if (parcelaDestaCompra && atual != StatusPedido.AGUARDANDO_PAGAMENTO
				&& (atual != StatusPedido.CANCELADO || pedido.getEstornoStatus() != null)) {
			return;
		}
		// Outra cobrança aprovada para um pedido que já foi pago (ou já está em andamento): pagamento em duplicidade.
		// Mantém a cobrança de referência do pedido (é a que o estorno usa) e deixa um aviso único para a equipe conferir.
		if (pedido.getAsaasPaymentId() != null && !pedido.getAsaasPaymentId().equals(pg.id())
				&& atual != StatusPedido.AGUARDANDO_PAGAMENTO && atual != StatusPedido.CANCELADO) {
			String aviso = "Pagamento adicional #" + pg.id() + " aprovado para um pedido que já estava pago. Conferir e estornar no Asaas.";
			log.warn("Pagamento {} aprovado em duplicidade para o pedido {} ({}).", pg.id(), pedido.getCodigo(), atual);
			if (pedido.getHistorico().stream().noneMatch(h -> aviso.equals(h.getObservacao()))) {
				pedido.registrarAlteracao(atual, atual, false, null, null, RESPONSAVEL, null, aviso);
				pedidoRepository.save(pedido);
			}
			return;
		}
		if (!parcelaDestaCompra) pedido.setAsaasPaymentId(pg.id());
		if (pg.parcelado()) pedido.setAsaasParcelamentoId(pg.parcelamentoId());
		pedido.setAsaasStatus(pg.status());

		if (!valorConfere(pg, pedido)) {
			log.warn("Pagamento {} aprovado com valor {} diferente do pedido {} ({}).", pg.id(), pg.valor(),
					pedido.getCodigo(), pedido.getTotal());
			pedido.registrarAlteracao(atual, atual, false, null, null, RESPONSAVEL, null,
					"Pagamento #" + pg.id() + " aprovado com valor diferente do pedido. Conferir no Asaas antes de seguir.");
		} else if (atual == StatusPedido.AGUARDANDO_PAGAMENTO) {
			pedido.setStatus(StatusPedido.PAGO);
			pedido.registrarAlteracao(atual, StatusPedido.PAGO, false, null, null, RESPONSAVEL, null,
					"Pagamento aprovado (Asaas #" + pg.id() + ").");
		} else if (atual == StatusPedido.CANCELADO) {
			// Pedido cancelado não é reaberto; pagamento aprovado após cancelamento é reembolsado.
			try {
				String linkBoleto = solicitarEstorno(pg.id(), pedido.getFormaPagamento() == FormaPagamento.BOLETO);
				marcarEstornoSolicitado(pedido, linkBoleto);
				pedido.registrarAlteracao(atual, atual, false, null, null, RESPONSAVEL, null,
						"Pagamento #" + pg.id() + " aprovado após cancelamento; estorno integral solicitado ao Asaas.");
			} catch (RuntimeException e) {
				aplicarFalhaEstorno(pedido);
				pedido.setAsaasStatus("approved_refund_pending");
				pedido.registrarAlteracao(atual, atual, false, null, null, RESPONSAVEL, null,
						"Pagamento #" + pg.id() + " aprovado após cancelamento; estorno automático falhou e requer nova tentativa.");
			}
		}
		// Cashback só quando ESTE pagamento fez o pedido virar PAGO. Pagamento com valor diferente do pedido
		// (acima ou abaixo) deixa o pedido aguardando conferência e não gera cashback.
		if (atual == StatusPedido.AGUARDANDO_PAGAMENTO && pedido.getStatus() == StatusPedido.PAGO && carteiraService != null) {
			carteiraService.creditarCashback(pedido.getUsuario().getId(), pedido.getSubtotal(), "CASHBACK-PEDIDO-" + pedido.getId());
		}
		pedidoRepository.save(pedido);
		if (atual == StatusPedido.AGUARDANDO_PAGAMENTO && pedido.getStatus() == StatusPedido.PAGO && eventos != null) {
			eventos.publishEvent(new PedidoStatusEvent(pedido.getId(), StatusPedido.PAGO));
		}
	}
}
