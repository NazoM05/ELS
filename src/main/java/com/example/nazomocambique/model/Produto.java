package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Inheritance(strategy = InheritanceType.JOINED)
public class Produto {
	/** Identificador da coleção especial Vice City (coluna colecao). */
	public static final String COLECAO_VICE_CITY = "VICE_CITY";
	/** Coleção Tricolor (camisas do time). */
	public static final String COLECAO_TRICOLOR = "TRICOLOR";
	/** Coleção de oversizeds da Urban Culture. */
	public static final String COLECAO_URBAN_CULTURE = "URBAN_CULTURE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true)
	private String nome;

	@Column(length = 50)
	private String cor; // nome da cor (ex.: "Rosa") ou código hexadecimal (ex.: "#e0577c")

	// true = ativo, false = inativo. Produto novo (ex.: tela de cadastro) já nasce ativo.
	@Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT TRUE")
	private boolean status = true;

	private String tamanho;
	private float preco;

	@Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
	private boolean outlet = false;

	@Column(name = "desconto_outlet")
	private Integer descontoOutlet;

	// Coleção especial do produto (ex.: "VICE_CITY"). Produto de coleção só aparece na página da coleção;
	// null = catálogo normal (Início e Outlet).
	@Column(length = 40)
	private String colecao;
	private String tipo;

	// Classificação da peça (obrigatória nas telas de cadastro e edição). Gravadas pelo nome da constante.
	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private Categoria categoria;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private Genero genero;
	// Nomes dos arquivos de imagem (colunas imagem_frente e imagem_costas). Resolvidos em /img/{nome}:
	// primeiro em uploads/img (enviados pelo admin), depois em static/img (ex.: camisa-militar.svg).
	private String imagemFrente;
	private String imagemCostas;

	// Outras duas posições da galeria (colunas imagem_modelo e imagem_guia_tamanhos), mesma resolução em /img/{nome}:
	// foto da peça vestida em um modelo e imagem com a tabela/guia de medidas.
	@Column(name = "imagem_modelo")
	private String imagemModelo;

	@Column(name = "imagem_guia_tamanhos")
	private String imagemGuiaTamanhos;

	@Column(length = 1000)
	private String descricao;

	// Estoque por tamanho (ex.: P=10, M=3). Só guarda tamanhos que o admin informou a quantidade.
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "produto_estoque", joinColumns = @JoinColumn(name = "produto_id"))
	@MapKeyColumn(name = "tamanho", length = 20)
	@Column(name = "quantidade")
	private Map<String, Integer> estoque = new HashMap<>();

	// Métricas. "vendidas" soma as unidades de cada pedido finalizado em /checkout.
	@Column(columnDefinition = "INTEGER DEFAULT 0")
	private Integer vendidas = 0;

	// Incrementada a cada acesso à página do produto na loja (/detalhes/{id}).
	@Column(columnDefinition = "INTEGER DEFAULT 0")
	private Integer visualizacoes = 0;

	private LocalDateTime criadoEm;
	private LocalDateTime atualizadoEm;

	// Tamanhos oferecidos nas telas de cadastro e edição (letras + numeração)
	public static final List<String> TAMANHOS_PADRAO = List.of("PP", "P", "M", "G", "GG", "XG", "Único",
			"36", "38", "40", "42", "44", "46");

	// Abaixo (ou igual) a esse número o tamanho é sinalizado como "poucas unidades"
	public static final int ESTOQUE_BAIXO = 5;

	private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	// Cores conhecidas (nome em minúsculas -> hexadecimal usado na amostra da tela de detalhes)
	private static final Map<String, String> CORES_CSS = Map.ofEntries(
			Map.entry("verde militar", "#6e7d47"),
			Map.entry("verde floresta", "#1f4d3a"),
			Map.entry("azul marinho", "#1f3a5f"),
			Map.entry("branco", "#ffffff"),
			Map.entry("rosa claro", "#f4d3dc"),
			Map.entry("preto", "#2b2b2b"),
			Map.entry("grafite", "#3a3a47"),
			Map.entry("cinza", "#8a9095"),
			Map.entry("cinza chumbo", "#797b81"),
			Map.entry("cinza mescla", "#a7a9ab"),
			Map.entry("off-white", "#efe9dc"),
			Map.entry("bordô", "#6b2230"),
			Map.entry("rosa", "#e58ca5"),
			Map.entry("rosa e branco", "#e0577c"),
			Map.entry("azul jeans", "#6e8eb9"),
			Map.entry("azul jeans escuro", "#3a4d67"),
			Map.entry("azul escuro", "#19283f"),
			Map.entry("verde petróleo", "#298c80"),
			Map.entry("caqui", "#8a7a52"),
			Map.entry("lilás", "#b79ad6"),
			Map.entry("pêssego", "#fbe3d6"),
			Map.entry("bege", "#e9d3b4"),
			Map.entry("caramelo", "#b4916d"),
			Map.entry("vermelho", "#b3202a"),
			Map.entry("azul celeste", "#0d80bf"),
			Map.entry("azul royal", "#1f4fbf"),
			Map.entry("azul claro", "#8fc3e8"),
			Map.entry("verde", "#2e8b57"),
			Map.entry("amarelo", "#f2c230"),
			Map.entry("laranja", "#e8772e"),
			Map.entry("roxo", "#5b2d8e"),
			Map.entry("marrom", "#6b4a2f"),
			Map.entry("vinho", "#5a1a2b"));

	public Produto() {
	}

	public Produto(Long id, String nome, String cor, boolean status, String tamanho, float preco, String tipo,
			String imagemFrente) {
		super();
		this.id = id;
		this.nome = nome;
		this.cor = cor;
		this.status = status;
		this.tamanho = tamanho;
		this.preco = preco;
		this.tipo = tipo;
		this.imagemFrente = imagemFrente;
	}

	/**
	 * Cor pronta para usar em CSS (#rrggbb) ou null quando a cor está vazia/desconhecida.
	 * Só devolve valores validados, então é seguro usar em th:style.
	 */
	@Transient
	public String getCorCss() {
		if (cor == null) {
			return null;
		}
		String chave = cor.trim().toLowerCase(Locale.ROOT);
		if (chave.matches("#([0-9a-f]{3}|[0-9a-f]{6})")) {
			return chave;
		}
		return CORES_CSS.get(chave);
	}

	/**
	 * Nome da cor para o cliente. Cor cadastrada por nome: o próprio nome, com a primeira letra maiúscula. Cor
	 * cadastrada como código (#0d80bf): o nome mais próximo da paleta da loja ("Azul celeste"), para a tela nunca
	 * mostrar código hexadecimal. null quando não há cor.
	 */
	@Transient
	public String getCorNome() {
		if (cor == null || cor.isBlank()) {
			return null;
		}
		String c = cor.trim();
		String hex = c.toLowerCase(Locale.ROOT);
		if (!hex.matches("#([0-9a-f]{3}|[0-9a-f]{6})")) {
			return Character.toUpperCase(c.charAt(0)) + c.substring(1);
		}
		if (hex.length() == 4) {
			hex = "#" + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2) + hex.charAt(3) + hex.charAt(3);
		}
		int[] alvo = rgb(hex);
		String melhor = null;
		long menor = Long.MAX_VALUE;
		for (Map.Entry<String, String> e : CORES_CSS.entrySet()) {
			if (e.getKey().contains(" e ")) continue; // "rosa e branco" é estampa, não cor única
			int[] r = rgb(e.getValue());
			long d = (long) (alvo[0] - r[0]) * (alvo[0] - r[0]) + (long) (alvo[1] - r[1]) * (alvo[1] - r[1])
					+ (long) (alvo[2] - r[2]) * (alvo[2] - r[2]);
			if (d < menor || (d == menor && e.getKey().compareTo(melhor) < 0)) {
				menor = d;
				melhor = e.getKey();
			}
		}
		return melhor == null ? null : Character.toUpperCase(melhor.charAt(0)) + melhor.substring(1);
	}

	private static int[] rgb(String hex) {
		return new int[] { Integer.parseInt(hex.substring(1, 3), 16), Integer.parseInt(hex.substring(3, 5), 16),
				Integer.parseInt(hex.substring(5, 7), 16) };
	}

	/**
	 * Tamanhos disponíveis do produto. O campo "tamanho" guarda os tamanhos separados por vírgula
	 * (ex.: "P,M,G"); este método devolve a lista pronta para a tela.
	 */
	@Transient
	public List<String> getTamanhosDisponiveis() {
		if (tamanho == null || tamanho.isBlank()) {
			return List.of();
		}
		return Arrays.stream(tamanho.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
	}

	/**
	 * Tamanho em formato de comparação: sem acentos, sem espaços nas pontas e em maiúsculas.
	 * O carrinho do navegador grava o tamanho em maiúsculas (ex.: "ÚNICO"), então a conferência
	 * com o cadastro do produto ("Único") precisa ignorar essas diferenças.
	 */
	public static String normalizarTamanho(String tamanho) {
		if (tamanho == null) {
			return "";
		}
		return Normalizer.normalize(tamanho.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
				.toUpperCase(Locale.ROOT);
	}

	/** Tamanho exatamente como está no cadastro do produto, ou null se o produto não oferece esse tamanho. */
	public String resolverTamanho(String informado) {
		String procurado = normalizarTamanho(informado);
		for (String t : getTamanhosDisponiveis()) {
			if (normalizarTamanho(t).equals(procurado)) {
				return t;
			}
		}
		return null;
	}

	/** Quantidade em estoque do tamanho (já resolvido); 0 quando não há estoque informado. */
	public int estoqueDoTamanho(String tamanhoResolvido) {
		Integer q = estoque == null || tamanhoResolvido == null ? null : estoque.get(tamanhoResolvido);
		return q == null ? 0 : Math.max(q, 0);
	}

	/** Primeiro tamanho com estoque (já vem selecionado na página do produto); null = esgotado. */
	@Transient
	public String getTamanhoInicial() {
		for (String t : getTamanhosDisponiveis()) {
			if (estoqueDoTamanho(t) > 0) {
				return t;
			}
		}
		return null;
	}

	/** Resumo para listagens, ex.: "Camiseta · Unissex"; null quando nenhum dos dois foi informado. */
	@Transient
	public String getClassificacao() {
		if (categoria != null && genero != null) {
			return categoria.getRotulo() + " · " + genero.getRotulo();
		}
		if (categoria != null) {
			return categoria.getRotulo();
		}
		return genero != null ? genero.getRotulo() : null;
	}

	/**
	 * Galeria da tela de detalhes, na ordem Frente, Verso, Modelo e Guia de tamanhos.
	 * Só entram as posições com nome de arquivo preenchido (nulo ou em branco é ignorado),
	 * então a tela nunca monta uma miniatura com src vazio.
	 */
	@Transient
	public List<ImagemGaleria> getGaleria() {
		List<ImagemGaleria> itens = new ArrayList<>();
		adicionarNaGaleria(itens, "frente", "Frente", "Frente", imagemFrente);
		adicionarNaGaleria(itens, "verso", "Verso", "Verso", imagemCostas);
		adicionarNaGaleria(itens, "modelo", "Foto com modelo", "Modelo", imagemModelo);
		adicionarNaGaleria(itens, "guia", "Guia de tamanhos (medidas em cm)", "Guia", imagemGuiaTamanhos);
		return itens;
	}

	private void adicionarNaGaleria(List<ImagemGaleria> itens, String chave, String rotulo, String rotuloCurto,
			String arquivo) {
		if (arquivo != null && !arquivo.isBlank()) {
			itens.add(new ImagemGaleria(chave, rotulo, rotuloCurto, arquivo.trim()));
		}
	}

	/** Preço promocional calculado para exibição quando o produto está no Outlet. */
	@Transient
	public double getPrecoComDescontoOutlet() {
		if (!outlet || descontoOutlet == null) return preco;
		return preco * (100 - descontoOutlet) / 100.0;
	}

	@PrePersist
	void aoCriar() {
		LocalDateTime agora = LocalDateTime.now();
		this.criadoEm = agora;
		this.atualizadoEm = agora;
	}

	@PreUpdate
	void aoAtualizar() {
		this.atualizadoEm = LocalDateTime.now();
	}

	/**
	 * Tamanhos mostrados como flags nas telas de cadastro/edição: os padrões mais
	 * qualquer tamanho já salvo no produto que não esteja na lista (assim nada se perde).
	 */
	@Transient
	public List<String> getTamanhosOpcoes() {
		Set<String> todos = new LinkedHashSet<>(TAMANHOS_PADRAO);
		todos.addAll(getTamanhosDisponiveis());
		return new ArrayList<>(todos);
	}

	// ---------- Insights da tela "Visualizar produto" ----------

	/** Soma do estoque informado; null quando nenhum tamanho tem estoque informado. */
	@Transient
	public Integer getEstoqueTotal() {
		if (estoque == null || estoque.isEmpty()) {
			return null;
		}
		return estoque.values().stream().filter(q -> q != null).mapToInt(Integer::intValue).sum();
	}

	/** Uma linha por tamanho disponível, com a situação do estoque (OK / BAIXO / ESGOTADO / NAO_INFORMADO). */
	@Transient
	public List<EstoqueTamanho> getEstoquePorTamanho() {
		List<EstoqueTamanho> linhas = new ArrayList<>();
		for (String t : getTamanhosDisponiveis()) {
			Integer q = estoque == null ? null : estoque.get(t);
			String situacao = q == null ? "NAO_INFORMADO" : q <= 0 ? "ESGOTADO" : q <= ESTOQUE_BAIXO ? "BAIXO" : "OK";
			linhas.add(new EstoqueTamanho(t, q, situacao));
		}
		return linhas;
	}

	@Transient
	public boolean isTemAlertaEstoque() {
		return getEstoquePorTamanho().stream()
				.anyMatch(l -> l.getSituacao().equals("ESGOTADO") || l.getSituacao().equals("BAIXO"));
	}

	@Transient
	public int getVendidasTotal() {
		return vendidas == null ? 0 : vendidas;
	}

	@Transient
	public int getVisualizacoesTotal() {
		return visualizacoes == null ? 0 : visualizacoes;
	}

	/** Receita estimada = unidades vendidas x preço atual (não há histórico de pedidos). */
	@Transient
	public BigDecimal getReceita() {
		return BigDecimal.valueOf(preco).multiply(BigDecimal.valueOf(getVendidasTotal()));
	}

	/** Conversão em % (vendidas / visualizações); null quando ainda não há visualizações. */
	@Transient
	public Double getTaxaConversao() {
		int views = getVisualizacoesTotal();
		return views == 0 ? null : getVendidasTotal() * 100.0 / views;
	}

	@Transient
	public String getCriadoEmFormatado() {
		return criadoEm == null ? null : criadoEm.format(FORMATO_DATA);
	}

	@Transient
	public String getAtualizadoEmFormatado() {
		return atualizadoEm == null ? null : atualizadoEm.format(FORMATO_DATA);
	}

	/** Uma foto da galeria da tela de detalhes (frente, verso, modelo ou guia de tamanhos). */
	public static class ImagemGaleria {
		private final String chave;
		private final String rotulo;
		private final String rotuloCurto;
		private final String arquivo;

		public ImagemGaleria(String chave, String rotulo, String rotuloCurto, String arquivo) {
			this.chave = chave;
			this.rotulo = rotulo;
			this.rotuloCurto = rotuloCurto;
			this.arquivo = arquivo;
		}

		public String getChave() { return chave; }
		public String getRotulo() { return rotulo; }
		public String getRotuloCurto() { return rotuloCurto; }
		public String getArquivo() { return arquivo; }
	}

	/** Dias em que um produto recém-cadastrado aparece como "Novo". */
	public static final int DIAS_NOVO = 30;

	/**
	 * Selo acima do nome na página do produto, calculado dos dados reais: "Novo" nos primeiros 30 dias e a faixa de
	 * vendas ("+10 vendidos", "+50 vendidos", "+100 vendidos"...). Vazio quando nenhum dos dois vale.
	 */
	@Transient
	public String getSeloStatus() {
		return seloStatus(LocalDateTime.now());
	}

	public String seloStatus(LocalDateTime agora) {
		List<String> partes = new ArrayList<>();
		if (criadoEm != null && criadoEm.isAfter(agora.minusDays(DIAS_NOVO))) {
			partes.add("Novo");
		}
		int v = vendidas == null ? 0 : vendidas;
		int faixa = 0;
		for (int f : new int[] { 1000, 500, 100, 50, 10 }) {
			if (v >= f) {
				faixa = f;
				break;
			}
		}
		if (faixa > 0) {
			partes.add("+" + faixa + " vendidos");
		}
		return String.join(" | ", partes);
	}

	/** Linha da tabela de estoque por tamanho. */
	public static class EstoqueTamanho {
		private final String tamanho;
		private final Integer quantidade;
		private final String situacao;

		public EstoqueTamanho(String tamanho, Integer quantidade, String situacao) {
			this.tamanho = tamanho;
			this.quantidade = quantidade;
			this.situacao = situacao;
		}

		public String getTamanho() { return tamanho; }
		public Integer getQuantidade() { return quantidade; }
		public String getSituacao() { return situacao; }
	}
}
