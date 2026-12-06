package com.example.nazomocambique.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Correção de digitação da busca: quando a busca não acha nada, troca cada palavra pela palavra mais parecida que
 * existe nos nomes dos produtos (sem acento e sem diferença de maiúscula), com até 1 erro em palavras curtas e até 2
 * nas maiores. "moleton" vira "moletom", "bone" vira "boné", "camizeta" vira "camiseta".
 */
public final class BuscaTolerante {

	private BuscaTolerante() {
	}

	/** Termo corrigido, ou null quando não há nada melhor (ou a correção dá o mesmo termo). */
	public static String corrigir(String termo, Collection<String> nomes) {
		if (termo == null || termo.isBlank() || nomes == null || nomes.isEmpty()) {
			return null;
		}
		// vocabulário: palavra sem acento -> forma original (a primeira encontrada)
		Map<String, String> vocabulario = new LinkedHashMap<>();
		for (String nome : nomes) {
			if (nome == null) {
				continue;
			}
			for (String palavra : nome.split("[^\\p{L}\\p{N}]+")) {
				if (palavra.length() >= 2) {
					vocabulario.putIfAbsent(simples(palavra), palavra.toLowerCase(Locale.ROOT));
				}
			}
		}
		List<String> saida = new ArrayList<>();
		boolean mudou = false;
		for (String palavra : termo.trim().split("\\s+")) {
			String chave = simples(palavra);
			String melhor = null;
			if (vocabulario.containsKey(chave)) {
				melhor = vocabulario.get(chave);
			} else if (chave.length() >= 3) {
				int limite = chave.length() <= 4 ? 1 : 2;
				int menor = Integer.MAX_VALUE;
				for (Map.Entry<String, String> e : vocabulario.entrySet()) {
					int d = distancia(chave, e.getKey(), limite);
					if (d <= limite && d < menor) {
						menor = d;
						melhor = e.getValue();
					}
				}
			}
			if (melhor == null) {
				saida.add(palavra);
			} else {
				if (!melhor.equalsIgnoreCase(palavra)) {
					mudou = true;
				}
				saida.add(melhor);
			}
		}
		return mudou ? String.join(" ", saida) : null;
	}

	/** Minúsculas e sem acento. */
	public static String simples(String texto) {
		return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
	}

	/** Distância de edição (Levenshtein), parando cedo quando já passou do limite. */
	static int distancia(String a, String b, int limite) {
		if (Math.abs(a.length() - b.length()) > limite) {
			return limite + 1;
		}
		int[] anterior = new int[b.length() + 1];
		int[] atual = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) {
			anterior[j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			atual[0] = i;
			int menorDaLinha = atual[0];
			for (int j = 1; j <= b.length(); j++) {
				int custo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				atual[j] = Math.min(Math.min(atual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + custo);
				menorDaLinha = Math.min(menorDaLinha, atual[j]);
			}
			if (menorDaLinha > limite) {
				return limite + 1;
			}
			int[] t = anterior;
			anterior = atual;
			atual = t;
		}
		return anterior[b.length()];
	}
}
