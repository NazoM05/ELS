package com.example.nazomocambique.model;

import java.util.List;
import java.util.Set;

/**
 * Recursos da loja que o admin liga ou desliga (tela Configurações > Recursos e acessibilidade), imutável.
 * Também diz quais ajudas de acessibilidade ficam disponíveis no botão da loja. Cada cliente escolhe o que usar
 * e a escolha fica no aparelho dele (localStorage); aqui só se define o que existe.
 */
public record Recursos(boolean noturno, boolean favoritos, boolean carrossel, boolean acessBotao,
		Set<String> daltonismo, boolean audio, boolean contraste, boolean fonte, boolean animacoes, int parcelas) {

	/** Parcelamento sem juros anunciado na loja: de 1 (não mostra) a 12 vezes. */
	public static final int PARCELAS_PADRAO = 3;
	public static final int PARCELAS_MAX = 12;

	public Recursos {
		parcelas = Math.max(1, Math.min(PARCELAS_MAX, parcelas));
	}

	/** Sem o parcelamento (telas e testes antigos): usa o padrão. */
	public Recursos(boolean noturno, boolean favoritos, boolean carrossel, boolean acessBotao, Set<String> daltonismo,
			boolean audio, boolean contraste, boolean fonte, boolean animacoes) {
		this(noturno, favoritos, carrossel, acessBotao, daltonismo, audio, contraste, fonte, animacoes, PARCELAS_PADRAO);
	}

	/** A loja mostra "Até Nx de R$ ..." nos cards e textos com {parcelas} só quando há mais de uma parcela. */
	public boolean mostraParcelamento() {
		return parcelas > 1;
	}

	/** Modos de daltonismo aceitos (valor usado no filtro e no armazenamento). */
	public static final List<String> MODOS = List.of("protanopia", "deuteranopia", "tritanopia", "acromatopsia");

	public static Recursos padrao() {
		return new Recursos(true, true, true, true, Set.copyOf(MODOS), true, true, true, true, PARCELAS_PADRAO);
	}

	public boolean temModo(String modo) {
		return daltonismo.contains(modo);
	}

	/**
	 * Configuração entregue ao navegador (meta tag lida por acessibilidade.js e theme.js). Só booleanos e nomes fixos
	 * de MODOS, por isso é seguro montar o JSON à mão.
	 */
	public String json() {
		StringBuilder modos = new StringBuilder();
		for (String m : MODOS) {
			if (daltonismo.contains(m)) {
				if (modos.length() > 0) {
					modos.append(',');
				}
				modos.append('"').append(m).append('"');
			}
		}
		return "{\"noturno\":" + noturno + ",\"favoritos\":" + favoritos + ",\"botao\":" + acessBotao + ",\"audio\":" + audio + ",\"contraste\":" + contraste
				+ ",\"fonte\":" + fonte + ",\"animacoes\":" + animacoes + ",\"daltonismo\":[" + modos + "]}";
	}
}
