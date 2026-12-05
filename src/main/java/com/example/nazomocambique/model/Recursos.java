package com.example.nazomocambique.model;

import java.util.List;
import java.util.Set;

/**
 * Recursos da loja que o admin liga ou desliga (tela Configurações > Recursos e acessibilidade), imutável.
 * Também diz quais ajudas de acessibilidade ficam disponíveis no botão da loja. Cada cliente escolhe o que usar
 * e a escolha fica no aparelho dele (localStorage); aqui só se define o que existe.
 */
public record Recursos(boolean noturno, boolean favoritos, boolean carrossel, boolean acessBotao,
		Set<String> daltonismo, boolean audio, boolean contraste, boolean fonte, boolean animacoes) {

	/** Modos de daltonismo aceitos (valor usado no filtro e no armazenamento). */
	public static final List<String> MODOS = List.of("protanopia", "deuteranopia", "tritanopia", "acromatopsia");

	public static Recursos padrao() {
		return new Recursos(true, true, true, true, Set.copyOf(MODOS), true, true, true, true);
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
