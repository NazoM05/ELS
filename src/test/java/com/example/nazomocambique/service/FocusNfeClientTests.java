package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.model.StatusNotaFiscal;
import com.example.nazomocambique.service.EmissorNotaFiscal.Resultado;

/** Conversão das respostas do Focus NFe (sem rede). */
class FocusNfeClientTests {

	private static final String BASE = "https://homologacao.focusnfe.com.br";

	@Test
	void autorizadaTrazNumeroChaveEUrlsCompletas() {
		Resultado r = FocusNfeClient.converter(Map.of("status", "autorizado", "numero", "535", "serie", "1",
				"chave_nfe", "NFe123", "caminho_danfe", "/arquivos/x/danfe.pdf", "caminho_xml_nota_fiscal", "/arquivos/x/nfe.xml",
				"mensagem_sefaz", "Autorizado o uso da NF-e"), BASE, StatusNotaFiscal.PROCESSANDO);
		assertEquals(StatusNotaFiscal.AUTORIZADA, r.status());
		assertEquals(BASE + "/arquivos/x/danfe.pdf", r.urlDanfe());
		assertEquals("535", r.numero());
	}

	@Test
	void statusDoProvedorMapeados() {
		assertEquals(StatusNotaFiscal.PROCESSANDO, FocusNfeClient.converter(Map.of("status", "processando_autorizacao"), BASE, StatusNotaFiscal.PENDENTE).status());
		assertEquals(StatusNotaFiscal.REJEITADA, FocusNfeClient.converter(Map.of("status", "erro_autorizacao", "mensagem_sefaz", "Rejeição: x"), BASE, StatusNotaFiscal.PENDENTE).status());
		assertEquals(StatusNotaFiscal.CANCELADA, FocusNfeClient.converter(Map.of("status", "cancelado"), BASE, StatusNotaFiscal.AUTORIZADA).status());
		assertEquals(StatusNotaFiscal.AUTORIZADA, FocusNfeClient.converter(Map.of("status", "erro_cancelamento"), BASE, StatusNotaFiscal.AUTORIZADA).status());
	}

	@Test
	void caminhoEstranhoNaoViraUrl() {
		assertEquals("", FocusNfeClient.url(BASE, "javascript:alert(1)"));
		assertEquals("", FocusNfeClient.url(BASE, "http://outro.site/x"));
	}

	@Test
	void mensagemDeErroExtraidaDoCorpo() {
		assertEquals("CNPJ inválido", FocusNfeClient.mensagemDe("{\"codigo\":\"requisicao_invalida\",\"mensagem\":\"CNPJ inválido\"}"));
	}
}
