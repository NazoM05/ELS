package com.example.nazomocambique.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Campanha da loja: um banner no carrossel da home e, nas campanhas novas, a página /colecao/{slug}.
 * Imutável. As três campanhas originais (fixa = true) mantêm as páginas de coleção que já existem no sistema.
 *
 * @param imagem   "static:arquivo.jpg" (vem com o projeto, em /img) ou nome de arquivo enviado (uploads/campanhas)
 * @param acento   cor de destaque #RRGGBB (maiúsculas) usada no título, no selo e no botão
 * @param produtos ids dos produtos da página da coleção, separados por vírgula (vazio nas fixas)
 */
public record Campanha(String id, String slug, String nome, String titulo1, String titulo2, String selo, String texto,
		String botao, String acento, String imagem, String alt, String produtos, LocalDate inicio, LocalDate fim,
		boolean ativa, boolean noCarrossel, boolean fixa) {

	public static final String PREFIXO_ESTATICA = "static:";

	public enum Estado {
		RASCUNHO("Rascunho"), AGENDADA("Agendada"), NO_AR("No ar"), ENCERRADA("Encerrada");

		private final String rotulo;

		Estado(String rotulo) {
			this.rotulo = rotulo;
		}

		public String rotulo() {
			return rotulo;
		}
	}

	public Estado estado(LocalDate hoje) {
		if (!ativa) {
			return Estado.RASCUNHO;
		}
		if (inicio != null && hoje.isBefore(inicio)) {
			return Estado.AGENDADA;
		}
		if (fim != null && hoje.isAfter(fim)) {
			return Estado.ENCERRADA;
		}
		return Estado.NO_AR;
	}

	public boolean noAr(LocalDate hoje) {
		return estado(hoje) == Estado.NO_AR;
	}

	/** Endereço da imagem do banner, pronto para th:src="@{...}". */
	public String imagemUrl() {
		if (imagem.startsWith(PREFIXO_ESTATICA)) {
			return "/img/" + imagem.substring(PREFIXO_ESTATICA.length());
		}
		return "/campanha-img/" + imagem;
	}

	/**
	 * Foto da faixa no topo da página da coleção. As coleções fixas têm uma foto própria, larga, com as peças à direita
	 * e espaço para o texto à esquerda; se o admin trocou a imagem da campanha, vale a imagem dele.
	 */
	public String imagemFaixaUrl() {
		if (fixa && imagem.startsWith(PREFIXO_ESTATICA) && FAIXAS_FIXAS.containsKey(slug)) {
			return "/img/faixa-" + slug + ".jpg?v=1";
		}
		return imagemUrl();
	}

	public String altFaixa() {
		if (fixa && imagem.startsWith(PREFIXO_ESTATICA) && FAIXAS_FIXAS.containsKey(slug)) {
			return FAIXAS_FIXAS.get(slug);
		}
		return alt;
	}

	private static final java.util.Map<String, String> FAIXAS_FIXAS = java.util.Map.of(
			"urban-culture", "Moletons e camisetas oversized da coleção dobrados sobre uma rampa de um skate park grafitado, com skate, gorro e tênis",
			"vice-city", "Moletom roxo, corta-vento, camiseta com coqueiros e camisa florida na areia da praia ao pôr do sol, com coco e rádio antigo",
			"tricolor", "Camisas listradas azul, preta e branca, regata azul, boné e bola sobre o gramado de um estádio iluminado à noite");

	public String link() {
		return "/colecao/" + slug;
	}

	/** Classe do slide: carrega a cor de destaque (ver CampanhaService#cssAcentos). */
	public String classeAcento() {
		return "promo-camp-" + id;
	}

	public String dataInicio() {
		return inicio == null ? "" : inicio.toString();
	}

	public String dataFim() {
		return fim == null ? "" : fim.toString();
	}

	public List<Long> idsProdutos() {
		List<Long> ids = new ArrayList<>();
		if (produtos == null || produtos.isBlank()) {
			return ids;
		}
		for (String parte : produtos.split(",")) {
			try {
				ids.add(Long.parseLong(parte.trim()));
			} catch (NumberFormatException e) {
				// id inválido é ignorado
			}
		}
		return ids;
	}

	public boolean temProduto(Long produtoId) {
		return idsProdutos().contains(produtoId);
	}

	public int totalProdutos() {
		return idsProdutos().size();
	}
}
