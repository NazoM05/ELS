package com.example.nazomocambique.service;

import java.util.Map;
import java.util.Optional;

import com.example.nazomocambique.model.StatusNotaFiscal;

/**
 * Provedor de emissão de NF-e (a implementação real é o FocusNfeClient; nos testes entra uma falsa). Trocar de
 * provedor (eNotas, PlugNotas, Bling...) significa escrever outra implementação desta interface.
 */
public interface EmissorNotaFiscal {

	/** Situação devolvida pelo provedor. Caminhos de DANFE/XML já vêm como URL completa. */
	record Resultado(StatusNotaFiscal status, String numero, String serie, String chaveAcesso, String urlDanfe,
			String urlXml, String mensagem) {
	}

	/** Envia a nota para autorização (assíncrono: normalmente volta PROCESSANDO). */
	Resultado emitir(String referencia, Map<String, Object> payload);

	/** Consulta pela referência; vazio se o provedor não conhece essa referência. */
	Optional<Resultado> consultar(String referencia);

	/** Pede o cancelamento de uma nota autorizada. */
	Resultado cancelar(String referencia, String justificativa);
}
