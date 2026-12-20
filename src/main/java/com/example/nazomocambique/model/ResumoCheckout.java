package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resumo do carrinho conferido no servidor: preço atual de cada produto, tamanho existente
 * e estoque disponível. "temErros" = pelo menos uma linha não pode ser vendida como está.
 */
public class ResumoCheckout {

	private final List<Linha> linhas;
	private final BigDecimal subtotal;
	private final BigDecimal frete;
	private final BigDecimal total;
	private final BigDecimal faltaParaFreteGratis;
	private final List<OpcaoFrete> opcoesFrete;
	private final OpcaoFrete freteEscolhido;

	/** frete null = estado ainda não informado; faltaParaFreteGratis null = já tem frete grátis (ou sem estado). */
	public ResumoCheckout(List<Linha> linhas, BigDecimal subtotal, BigDecimal frete, BigDecimal faltaParaFreteGratis) {
		this(linhas, subtotal, frete, faltaParaFreteGratis, List.of(), null);
	}

	/** opcoesFrete = formas de entrega cotadas (Melhor Envio ou regra da loja); freteEscolhido = a que vale no total. */
	public ResumoCheckout(List<Linha> linhas, BigDecimal subtotal, BigDecimal frete, BigDecimal faltaParaFreteGratis,
			List<OpcaoFrete> opcoesFrete, OpcaoFrete freteEscolhido) {
		this.linhas = linhas;
		this.subtotal = subtotal;
		this.frete = frete;
		this.total = frete == null ? subtotal : subtotal.add(frete);
		this.faltaParaFreteGratis = faltaParaFreteGratis;
		this.opcoesFrete = opcoesFrete;
		this.freteEscolhido = freteEscolhido;
	}

	public List<Linha> getLinhas() { return linhas; }
	public BigDecimal getSubtotal() { return subtotal; }
	public BigDecimal getFrete() { return frete; }
	public BigDecimal getTotal() { return total; }
	public BigDecimal getFaltaParaFreteGratis() { return faltaParaFreteGratis; }
	public List<OpcaoFrete> getOpcoesFrete() { return opcoesFrete; }
	public OpcaoFrete getFreteEscolhido() { return freteEscolhido; }

	/** Soma dos itens vendáveis a preço cheio. */
	public BigDecimal getSubtotalOriginal() {
		return linhas.stream().filter(l -> l.getErro() == null).map(Linha::getTotalOriginal)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	/** Quanto o cliente economiza com as promoções (zero quando nenhum item está em promoção). */
	public BigDecimal getDesconto() { return getSubtotalOriginal().subtract(subtotal).max(BigDecimal.ZERO); }
	public boolean isTemDesconto() { return getDesconto().signum() > 0; }

	/**
	 * Progresso (0 a 100) da barra de frete grátis. null = ainda não dá para medir (estado não informado).
	 * Sem "faltaParaFreteGratis" o frete grátis já foi conquistado.
	 */
	public Integer getProgressoFreteGratis() {
		if (frete == null) return null;
		if (faltaParaFreteGratis == null) return 100;
		BigDecimal meta = subtotal.add(faltaParaFreteGratis);
		if (meta.signum() <= 0) return 100;
		return Math.min(99, subtotal.multiply(BigDecimal.valueOf(100)).divide(meta, 0, java.math.RoundingMode.DOWN).intValue());
	}

	/** Soma dos itens SEM desconto (Outlet/promoção): só sobre ela vale o desconto de cupom. */
	public BigDecimal getSubtotalSemPromocao() {
		return linhas.stream().filter(l -> l.getErro() == null && !l.isEmPromocao()).map(Linha::getTotal)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	public boolean isVazio() { return linhas.isEmpty(); }
	public boolean isTemErros() { return linhas.stream().anyMatch(l -> l.getErro() != null); }
	public boolean isFreteGratis() { return frete != null && frete.signum() == 0; }
	public boolean isFreteACombinar() { return freteEscolhido != null && "UBER_FLASH".equals(freteEscolhido.codigo()); }
	public boolean isFreteDefinido() { return frete != null; }
	/** Unidades que entram no subtotal (linhas com problema ficam de fora). */
	public int getQuantidadeTotal() { return linhas.stream().filter(l -> l.getErro() == null).mapToInt(Linha::getQuantidade).sum(); }

	/** Uma linha do resumo. "parametro" é o valor enviado de volta no formulário (id:tamanho:quantidade). */
	public static class Linha {
		private final Long produtoId;
		private final String nome;
		private final String imagem;
		private final String tamanho;
		private final int quantidade;
		private final BigDecimal precoUnitario;
		private final Integer disponivel;
		private final String erro;

		public Linha(Long produtoId, String nome, String imagem, String tamanho, int quantidade,
				BigDecimal precoUnitario, Integer disponivel, String erro) {
			this.produtoId = produtoId;
			this.nome = nome;
			this.imagem = imagem;
			this.tamanho = tamanho;
			this.quantidade = quantidade;
			this.precoUnitario = precoUnitario;
			this.disponivel = disponivel;
			this.erro = erro;
		}

		/** Preço cheio (antes do desconto do Outlet); null quando o item não está em promoção. */
		private BigDecimal precoOriginal;

		public Linha comPrecoOriginal(BigDecimal original) {
			this.precoOriginal = original != null && precoUnitario != null && original.compareTo(precoUnitario) > 0 ? original : null;
			return this;
		}

		public BigDecimal getPrecoOriginal() { return precoOriginal; }
		public boolean isEmPromocao() { return precoOriginal != null; }

		/** Total da linha a preço cheio (igual ao total quando não há promoção). */
		public BigDecimal getTotalOriginal() {
			return precoOriginal == null ? getTotal() : precoOriginal.multiply(BigDecimal.valueOf(quantidade));
		}

		public Long getProdutoId() { return produtoId; }
		public String getNome() { return nome; }
		public String getImagem() { return imagem; }
		public String getTamanho() { return tamanho; }
		public int getQuantidade() { return quantidade; }
		public BigDecimal getPrecoUnitario() { return precoUnitario; }
		public Integer getDisponivel() { return disponivel; }
		public String getErro() { return erro; }

		public BigDecimal getTotal() {
			return precoUnitario == null ? BigDecimal.ZERO : precoUnitario.multiply(BigDecimal.valueOf(quantidade));
		}

		public String getParametro() {
			return produtoId + ":" + tamanho + ":" + quantidade;
		}
	}
}
