package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;

/**
 * Pedido gerado na finalização da compra (/checkout). Guarda uma cópia do nome e do preço de cada
 * item no momento da compra, então editar o produto depois não altera pedidos antigos.
 */
@Entity
@jakarta.persistence.Table(name = "pedido", indexes = {
		@jakarta.persistence.Index(name = "idx_pedido_asaas_payment_id", columnList = "asaas_payment_id"),
		@jakarta.persistence.Index(name = "idx_pedido_cupom_codigo", columnList = "cupom_codigo") })
@Getter
@Setter
public class Pedido {

	private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Código de acompanhamento mostrado ao cliente e usado pela equipe (ex.: EL-261120-7K3Q). */
	@Column(nullable = false, unique = true, updatable = false, length = 20)
	private String codigo;

	@Enumerated(EnumType.STRING)
	@Column(length = 30, nullable = false)
	private StatusPedido status = StatusPedido.AGUARDANDO_PAGAMENTO;

	/** Código de rastreio dos Correios/transportadora, preenchido pela equipe no envio. */
	@Column(length = 40)
	private String codigoRastreio;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	// Entrega
	@Column(nullable = false, length = 80)
	private String nomeDestinatario;

	/**
	 * CPF informado no checkout para esta compra (só dígitos). Vale para a cobrança e a nota fiscal deste pedido e
	 * nunca é gravado no cadastro do cliente. Pedidos antigos (sem este campo) usam o CPF do cadastro.
	 */
	@Column(length = 11)
	private String cpfPagador;

	@Column(length = 11)
	private String telefone; // só dígitos (DDD + número)

	@Column(length = 8)
	private String cep; // só dígitos

	@Column(length = 150)
	private String endereco;

	@Column(length = 20)
	private String numero;

	@Column(length = 60)
	private String complemento;

	@Column(length = 80)
	private String bairro;

	@Column(length = 80)
	private String cidade;

	@Column(length = 2)
	private String uf;

	@Enumerated(EnumType.STRING)
	@Column(length = 20, nullable = false)
	private FormaPagamento formaPagamento;

	// Valores calculados no servidor a partir do preço atual de cada produto
	@Column(precision = 10, scale = 2, nullable = false)
	private BigDecimal subtotal;

	@Column(precision = 10, scale = 2, nullable = false)
	private BigDecimal frete;

	// Forma de entrega escolhida (ex.: "PAC") e prazo em dias úteis, copiados no momento da compra
	@Column(length = 60)
	private String servicoFrete;

	private Integer prazoFreteDias;

	/** Código do serviço dos Correios escolhido no checkout (ex.: 03298), ou "PADRAO" para o frete fixo da loja. */
	@Column(length = 10)
	private String servicoFreteCodigo;

	// Etiqueta de envio: dados devolvidos pelos Correios na pré-postagem (nunca preenchidos pela loja)
	@Column(length = 40)
	private String correiosIdPrePostagem;

	/** Código de rastreamento gerado pelos Correios (ex.: AA123456789BR). Só vai para o rastreio do cliente no envio. */
	@Column(length = 13)
	private String correiosCodigoObjeto;

	private LocalDateTime etiquetaGeradaEm;

	@Column(precision = 10, scale = 2, nullable = false)
	private BigDecimal total;

	@Column(precision = 10, scale = 2, nullable = false)
	private BigDecimal cashbackUsado = BigDecimal.ZERO;

	/** Cupom usado na compra (código em maiúsculas) e o desconto que ele deu nos produtos. */
	@Column(length = 30)
	private String cupomCodigo;

	@Column(precision = 10, scale = 2)
	private BigDecimal descontoCupom;

	private LocalDateTime criadoEm;

	private LocalDateTime atualizadoEm;

	// Pagamento pelo Asaas (Pix): identificador textual da cobrança e status no gateway.
	@Column(length = 80)
	private String asaasPaymentId;

	@Column(length = 40)
	private String asaasStatus;

	/**
	 * Estorno do pagamento (só pedidos cancelados com pagamento aprovado). null = sem estorno.
	 * SOLICITADO = aguardando (nova) tentativa; EM_PROCESSAMENTO = Asaas aceitou o pedido de estorno;
	 * CONFIRMADO = Asaas informou REFUNDED; FALHOU = esgotou as tentativas automáticas (fazer no painel do Asaas).
	 */
	@Column(length = 20)
	private String estornoStatus;

	private Integer estornoTentativas;

	private LocalDateTime estornoProximaEm;

	/** URL da fatura hospedada pelo Asaas (cartão) e PDF do boleto, sem armazenar dados de cartão. */
	@Column(length = 500)
	private String asaasInvoiceUrl;

	@Column(length = 500)
	private String asaasBankSlipUrl;

	/**
	 * Cartão parcelado: vezes escolhidas, total cobrado no cartão (o total do pedido mais os juros, quando houver) e
	 * o id do parcelamento no Asaas (todas as parcelas apontam para ele). null = cartão à vista ou outra forma.
	 */
	private Integer parcelasCartao;

	@Column(precision = 12, scale = 2)
	private java.math.BigDecimal totalCartao;

	@Column(length = 80)
	private String asaasParcelamentoId;

	/** Código "copia e cola" do Pix. */
	@Column(length = 1024)
	private String pixCopiaECola;

	/** Imagem PNG do QR Code em base64. (Sem @Lob: no PostgreSQL ele vira "oid", que só lê dentro de transação.) */
	@Column(length = 100000)
	private String pixQrBase64;

	private LocalDateTime pixExpiraEm;

	@OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
	@OrderBy("id")
	private List<ItemPedido> itens = new ArrayList<>();

	// LAZY: "itens" já é EAGER e o Hibernate não carrega duas listas EAGER juntas
	@OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<HistoricoPedido> historico = new ArrayList<>();

	@PrePersist
	void aoCriar() {
		this.criadoEm = LocalDateTime.now();
		this.atualizadoEm = this.criadoEm;
	}

	/** Linha de criação do pedido (não há etapa anterior). */
	public void registrar(StatusPedido status, String responsavel, String observacao) {
		registrarAlteracao(null, status, false, null, null, responsavel, null, observacao);
	}

	/**
	 * Grava uma linha no histórico com os valores anterior e novo da etapa (e do rastreio, quando mudou),
	 * quem fez (nome e login) e quando.
	 */
	public void registrarAlteracao(StatusPedido statusAnterior, StatusPedido statusNovo, boolean alterouRastreio,
			String rastreioAnterior, String rastreioNovo, String responsavel, String usuarioLogin, String observacao) {
		HistoricoPedido h = new HistoricoPedido();
		h.setPedido(this);
		h.setStatusAnterior(statusAnterior);
		h.setStatus(statusNovo);
		h.setAlterouRastreio(alterouRastreio);
		h.setRastreioAnterior(alterouRastreio ? rastreioAnterior : null);
		h.setRastreioNovo(alterouRastreio ? rastreioNovo : null);
		h.setResponsavel(responsavel);
		h.setUsuarioLogin(usuarioLogin);
		h.setObservacao(observacao);
		h.setCriadoEm(LocalDateTime.now());
		historico.add(h);
		this.atualizadoEm = h.getCriadoEm();
	}

	public void adicionarItem(ItemPedido item) {
		item.setPedido(this);
		itens.add(item);
	}

	@Transient
	public int getQuantidadeTotal() {
		return itens.stream().mapToInt(ItemPedido::getQuantidade).sum();
	}

	@Transient
	public String getCriadoEmFormatado() {
		return criadoEm == null ? null : criadoEm.format(FORMATO_DATA);
	}

	/** Ex.: "Rua das Flores, 123 - Apto 4 - Centro - Porto Alegre/RS - CEP 90000-000" */
	@Transient
	public String getEnderecoCompleto() {
		StringBuilder sb = new StringBuilder();
		sb.append(endereco).append(", ").append(numero);
		if (complemento != null && !complemento.isBlank()) {
			sb.append(" - ").append(complemento);
		}
		sb.append(" - ").append(bairro).append(" - ").append(cidade).append('/').append(uf);
		if (cep != null && cep.length() == 8) {
			sb.append(" - CEP ").append(cep, 0, 5).append('-').append(cep.substring(5));
		}
		return sb.toString();
	}

	/** Histórico do mais novo para o mais antigo (como a equipe lê). */
	@Transient
	public List<HistoricoPedido> getHistoricoRecente() {
		List<HistoricoPedido> copia = new ArrayList<>(historico);
		java.util.Collections.reverse(copia);
		return copia;
	}

	@Transient
	public String getAtualizadoEmFormatado() {
		return atualizadoEm == null ? null : atualizadoEm.format(FORMATO_DATA);
	}

	/** Telefone com máscara: (51) 99999-9999 ou (51) 3333-4444. */
	@Transient
	public String getCpfParaCobranca() {
		if (cpfPagador != null && !cpfPagador.isBlank()) {
			return cpfPagador;
		}
		return usuario == null ? null : usuario.getCpf();
	}

	public String getTelefoneFormatado() {
		if (telefone == null || telefone.length() < 10) {
			return telefone;
		}
		int corte = telefone.length() == 11 ? 7 : 6;
		return "(" + telefone.substring(0, 2) + ") " + telefone.substring(2, corte) + "-" + telefone.substring(corte);
	}

	/** A pré-postagem já foi criada nos Correios e o pedido tem código de objeto. */
	@Transient
	public boolean isEtiquetaGerada() {
		return correiosCodigoObjeto != null && !correiosCodigoObjeto.isBlank();
	}

	/** CEP com máscara: 90000-000. */
	@Transient
	public String getCepFormatado() {
		return cep != null && cep.length() == 8 ? cep.substring(0, 5) + "-" + cep.substring(5) : cep;
	}

	@Transient
	public String getEtiquetaGeradaEmFormatado() {
		return etiquetaGeradaEm == null ? null : etiquetaGeradaEm.format(FORMATO_DATA);
	}

	/** Pedido feito com Pix que ainda espera o pagamento. */
	@Transient
	public boolean isAguardandoPix() {
		return status == StatusPedido.AGUARDANDO_PAGAMENTO && formaPagamento == FormaPagamento.PIX;
	}

	/** Existe um Pix gerado que ainda não venceu. */
	@Transient
	public boolean isPixAtivo() {
		return isAguardandoPix() && pixCopiaECola != null && pixExpiraEm != null && pixExpiraEm.isAfter(LocalDateTime.now());
	}

	@Transient
	public String getPixExpiraEmFormatado() {
		return pixExpiraEm == null ? null : pixExpiraEm.format(FORMATO_DATA);
	}

	@Transient
	public boolean isFreteGratis() {
		return frete != null && frete.signum() == 0;
	}

	/** Situação do pagamento em palavras simples, para a conferência da separação. */
	@Transient
	public String getPagamentoRotulo() {
		if (status == StatusPedido.CANCELADO) {
			return "Cancelado";
		}
		return status == StatusPedido.AGUARDANDO_PAGAMENTO ? "Aguardando pagamento" : "Pago";
	}

	/** Sufixo da classe CSS da etiqueta de pagamento (reaproveita as cores das etapas). */
	@Transient
	public String getPagamentoClasse() {
		if (status == StatusPedido.CANCELADO) {
			return "cancelado";
		}
		return status == StatusPedido.AGUARDANDO_PAGAMENTO ? "aguardando" : "pago";
	}

	/** Pagamento confirmado (pedido liberado para separar). */
	@Transient
	public boolean isPagamentoConfirmado() {
		return status != StatusPedido.AGUARDANDO_PAGAMENTO && status != StatusPedido.CANCELADO;
	}

	/** Texto do estorno para as telas; vazio quando não há estorno. */
	public String getEstornoRotulo() {
		if (estornoStatus == null) return "";
		return switch (estornoStatus) {
			case "SOLICITADO" -> "Estorno aguardando nova tentativa";
			case "EM_PROCESSAMENTO" -> "Estorno solicitado ao Asaas (aguardando confirmação)";
			case "CONFIRMADO" -> "Estorno confirmado pelo Asaas";
			case "FALHOU" -> "Estorno falhou: fazer manualmente no Asaas";
			default -> estornoStatus;
		};
	}

	public boolean isTemCupom() {
		return cupomCodigo != null && descontoCupom != null && descontoCupom.signum() > 0;
	}

	/** Desconto do cupom (zero quando não houve cupom). */
	public BigDecimal getDescontoCupomOuZero() {
		return descontoCupom == null ? BigDecimal.ZERO : descontoCupom;
	}

	public Integer getParcelasCartao() { return parcelasCartao; }
	public void setParcelasCartao(Integer parcelasCartao) { this.parcelasCartao = parcelasCartao; }
	public java.math.BigDecimal getTotalCartao() { return totalCartao; }
	public void setTotalCartao(java.math.BigDecimal totalCartao) { this.totalCartao = totalCartao; }
	public String getAsaasParcelamentoId() { return asaasParcelamentoId; }
	public void setAsaasParcelamentoId(String asaasParcelamentoId) { this.asaasParcelamentoId = asaasParcelamentoId; }

	/** Pago no cartão em mais de uma vez. */
	public boolean isParcelado() { return parcelasCartao != null && parcelasCartao > 1; }

	/** Juros cobrados no cartão (total no cartão menos o total do pedido); zero quando não houve juros. */
	public java.math.BigDecimal getJurosCartao() {
		if (totalCartao == null || getTotal() == null) return java.math.BigDecimal.ZERO;
		java.math.BigDecimal j = totalCartao.subtract(getTotal());
		return j.signum() > 0 ? j : java.math.BigDecimal.ZERO;
	}
}
