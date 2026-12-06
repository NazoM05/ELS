package com.example.nazomocambique.service;

import java.util.Map;
import java.util.Optional;

import com.example.nazomocambique.model.StatusNotaFiscal;

/**
 * Emissor de ESTUDO (usado pelo FocusNfeClient quando fiscal.ambiente=simulado; não é um bean separado)
 *  (fiscal.ambiente=simulado): não fala com SEFAZ nem com provedor. "Autoriza" na hora uma nota
 * FICTÍCIA, com número, série e chave de acesso inventados e marcados como simulados, e a DANFE da loja leva a
 * faixa "SEM VALOR FISCAL". Serve para o projeto de curso mostrar o fluxo completo (pagamento, nota, e-mail) sem CNPJ.
 */
public class EmissorSimulado implements EmissorNotaFiscal {

	/** Valor de urlDanfe que manda o sistema abrir a DANFE simulada da própria loja (e não um PDF do provedor). */
	public static final String DANFE_SIMULADA = "/simulada";
	public static final String SERIE = "SIM";

	@Override
	public Resultado emitir(String referencia, Map<String, Object> payload) {
		return new Resultado(StatusNotaFiscal.AUTORIZADA, numero(referencia), SERIE, chave(referencia), DANFE_SIMULADA, "",
				"NOTA SIMULADA: sem valor fiscal (fiscal.ambiente=simulado).");
	}

	@Override
	public Optional<Resultado> consultar(String referencia) {
		return Optional.empty(); // já nasce autorizada; nada a consultar
	}

	@Override
	public Resultado cancelar(String referencia, String justificativa) {
		return new Resultado(StatusNotaFiscal.CANCELADA, numero(referencia), SERIE, chave(referencia), DANFE_SIMULADA, "",
				"NOTA SIMULADA cancelada: sem valor fiscal.");
	}

	/** Número fictício estável para a mesma referência. */
	static String numero(String referencia) {
		return String.valueOf(Math.floorMod(referencia == null ? 0 : referencia.hashCode(), 900_000) + 1);
	}

	/**
	 * 44 dígitos como a chave real, mas começando com "00" (não existe UF com esse código) e sem dígito verificador
	 * válido: não passa em nenhuma consulta da SEFAZ.
	 */
	static String chave(String referencia) {
		long h = Math.floorMod(referencia == null ? 0 : referencia.hashCode(), 1_000_000_000L);
		String corpo = String.format("%042d", h * 1_000_003L % 1_000_000_000_000_000_000L);
		return "00" + corpo;
	}
}
