package com.example.nazomocambique.model;

/**
 * Categoria do produto (tipo de peça). Gravada no banco pelo nome da constante (ex.: CALCA);
 * o rótulo é o texto mostrado nas telas e nos filtros da loja.
 * Para criar uma categoria nova, basta acrescentar uma linha aqui.
 */
public enum Categoria {
	ACESSORIOS("Acessórios"),
	BERMUDA("Bermuda e Short"),
	BLUSA("Blusa"),
	CALCA("Calça"),
	CAMISA("Camisa"),
	CAMISETA("Camiseta"),
	JAQUETA("Jaqueta"),
	MOLETOM("Moletom"),
	SAIA("Saia"),
	VESTIDO("Vestido");

	private final String rotulo;

	Categoria(String rotulo) {
		this.rotulo = rotulo;
	}

	public String getRotulo() {
		return rotulo;
	}

	/** Converte o texto recebido na URL/formulário; vazio ou desconhecido vira null (= sem filtro). */
	public static Categoria deTexto(String texto) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		try {
			return valueOf(texto.trim().toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * Busca que é só o nome de uma categoria ("calças", "Calca", "moletons", "shorts", "acessório") vira essa categoria;
	 * qualquer outra coisa (inclusive "calça preta") devolve null e segue como busca por nome.
	 */
	public static Categoria daBusca(String termo) {
		String t = chave(termo);
		if (t.isEmpty()) {
			return null;
		}
		for (Categoria c : values()) {
			if (chave(c.name()).equals(t)) {
				return c;
			}
			for (String palavra : c.rotulo.split("\\s+")) {
				if (palavra.length() > 2 && chave(palavra).equals(t)) {
					return c;
				}
			}
		}
		return null;
	}

	/** Minúsculas, sem acento e no singular ("moletons" → "moletom", "calcas" → "calca"). */
	private static String chave(String texto) {
		if (texto == null) {
			return "";
		}
		String t = java.text.Normalizer.normalize(texto.trim(), java.text.Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
		if (t.endsWith("ns")) {
			return t.substring(0, t.length() - 2) + "m";
		}
		return t.endsWith("s") ? t.substring(0, t.length() - 1) : t;
	}

	/**
	 * Várias categorias de uma vez: aceita "CALCA,CAMISETA" (o Spring junta com vírgula os valores repetidos de
	 * ?categoria=CALCA&categoria=CAMISETA). Ignora vazios e desconhecidos; sem repetição, na ordem da lista de categorias.
	 */
	public static java.util.List<Categoria> listaDeTexto(String texto) {
		if (texto == null || texto.isBlank()) {
			return java.util.List.of();
		}
		java.util.EnumSet<Categoria> escolhidas = java.util.EnumSet.noneOf(Categoria.class);
		for (String parte : texto.split(",")) {
			Categoria c = deTexto(parte);
			if (c != null) {
				escolhidas.add(c);
			}
		}
		return java.util.List.copyOf(escolhidas);
	}
}
