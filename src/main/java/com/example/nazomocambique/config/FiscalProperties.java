package com.example.nazomocambique.config;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Emissão de NF-e (nota fiscal de produto, modelo 55) por um provedor fiscal (hoje: Focus NFe). Prefixo "fiscal.".
 * Desligada por padrão. O ambiente padrão é HOMOLOGAÇÃO (sem valor fiscal): produção só com fiscal.ambiente=producao.
 *
 * A loja NÃO adivinha dado tributário: NCM, CFOP e situação tributária vêm daqui e devem ser confirmados pelo
 * contador. Sem NCM da categoria do produto, a nota não é emitida.
 */
@ConfigurationProperties(prefix = "fiscal")
public record FiscalProperties(
		boolean enabled,
		String ambiente,
		String baseUrl,
		String token,
		Duration timeout,
		String cnpjEmitente,
		String ufEmitente,
		String naturezaOperacao,
		String cfopInterno,
		String cfopInterestadual,
		String icmsOrigem,
		String icmsSituacaoTributaria,
		String pisSituacaoTributaria,
		String cofinsSituacaoTributaria,
		String ncmPadrao,
		Map<String, String> ncmPorCategoria) {

	public static final String NOME_HOMOLOGACAO = "NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";

	public FiscalProperties {
		String amb = texto(ambiente).toLowerCase(Locale.ROOT);
		ambiente = "producao".equals(amb) ? "producao" : ("simulado".equals(amb) ? "simulado" : "homologacao");
		baseUrl = texto(baseUrl).isEmpty()
				? ("producao".equals(ambiente) ? "https://api.focusnfe.com.br" : "https://homologacao.focusnfe.com.br")
				: texto(baseUrl).replaceAll("/+$", "");
		token = texto(token);
		timeout = timeout == null ? Duration.ofSeconds(15) : timeout;
		cnpjEmitente = texto(cnpjEmitente).replaceAll("\\D", "");
		ufEmitente = texto(ufEmitente).toUpperCase(Locale.ROOT);
		if ("simulado".equals(ambiente)) { // simulação para estudo: sem empresa de verdade, dados fictícios e claramente marcados
			if (cnpjEmitente.length() != 14) cnpjEmitente = CNPJ_SIMULADO;
			if (ufEmitente.length() != 2) ufEmitente = "SP";
		}
		naturezaOperacao = texto(naturezaOperacao).isEmpty() ? "Venda de mercadoria" : texto(naturezaOperacao);
		cfopInterno = texto(cfopInterno).isEmpty() ? "5102" : texto(cfopInterno);
		cfopInterestadual = texto(cfopInterestadual).isEmpty() ? "6102" : texto(cfopInterestadual);
		icmsOrigem = texto(icmsOrigem).isEmpty() ? "0" : texto(icmsOrigem);
		icmsSituacaoTributaria = texto(icmsSituacaoTributaria).isEmpty() ? "102" : texto(icmsSituacaoTributaria);
		pisSituacaoTributaria = texto(pisSituacaoTributaria).isEmpty() ? "99" : texto(pisSituacaoTributaria);
		cofinsSituacaoTributaria = texto(cofinsSituacaoTributaria).isEmpty() ? "99" : texto(cofinsSituacaoTributaria);
		ncmPadrao = texto(ncmPadrao).replaceAll("\\D", "");
		Map<String, String> mapa = new HashMap<>();
		if (ncmPorCategoria != null) {
			ncmPorCategoria.forEach((k, v) -> mapa.put(texto(k).toUpperCase(Locale.ROOT), texto(v).replaceAll("\\D", "")));
		}
		ncmPorCategoria = Map.copyOf(mapa);
	}

	public static final String CNPJ_SIMULADO = "00000000000000";

	public boolean homologacao() {
		return "homologacao".equals(ambiente);
	}

	/** Modo de estudo: nenhuma nota é enviada à SEFAZ; a loja gera uma DANFE fictícia, sem valor fiscal. */
	public boolean simulado() {
		return "simulado".equals(ambiente);
	}

	/** Ligada, com token e com os dados mínimos do emitente (na simulação basta estar ligada). */
	public boolean configurado() {
		if (simulado()) return enabled;
		return enabled && !token.isEmpty() && cnpjEmitente.length() == 14 && ufEmitente.length() == 2;
	}

	/** NCM (8 dígitos) da categoria; vazio se não configurado. */
	public String ncmDe(String categoria) {
		if (simulado() && ncmPadrao.length() != 8 && (categoria == null || ncmPorCategoria.getOrDefault(categoria.toUpperCase(Locale.ROOT), "").length() != 8)) {
			return "00000000";
		}
		String especifico = categoria == null ? "" : ncmPorCategoria.getOrDefault(categoria.toUpperCase(Locale.ROOT), "");
		return especifico.length() == 8 ? especifico : (ncmPadrao.length() == 8 ? ncmPadrao : "");
	}

	private static String texto(String s) {
		return s == null ? "" : s.trim();
	}
}
