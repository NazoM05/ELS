package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.StatusNotaFiscal;
import com.example.nazomocambique.service.EmissorNotaFiscal.Resultado;

/** Modo "simulado" da NF-e (projeto de curso): sem CNPJ, sem token, sem rede, sempre marcado como sem valor fiscal. */
class NfeSimuladaTests {

	private static FiscalProperties props(boolean enabled, String ambiente) {
		return new FiscalProperties(enabled, ambiente, null, null, null, null, null, null, null, null, null, null, null, null, null,
				Map.of());
	}

	@Test
	void simuladoFuncionaSemTokenCnpjUfNemNcm() {
		FiscalProperties p = props(true, "SIMULADO");
		assertTrue(p.simulado());
		assertFalse(p.homologacao());
		assertTrue(p.configurado());
		assertEquals(FiscalProperties.CNPJ_SIMULADO, p.cnpjEmitente());
		assertEquals("SP", p.ufEmitente());
		assertEquals("00000000", p.ncmDe("CAMISETA"));
	}

	@Test
	void simuladoDesligadoNaoEstaConfigurado() {
		assertFalse(props(false, "simulado").configurado());
	}

	@Test
	void homologacaoContinuaExigindoTokenECnpj() {
		FiscalProperties p = props(true, "homologacao");
		assertFalse(p.simulado());
		assertFalse(p.configurado());
		assertEquals("", p.ncmDe("CAMISETA"));
	}

	@Test
	void emissorGeraNotaAutorizadaFicticiaEEstavel() {
		EmissorSimulado e = new EmissorSimulado();
		Resultado r = e.emitir("NF-EL-1", Map.of());
		assertEquals(StatusNotaFiscal.AUTORIZADA, r.status());
		assertEquals(EmissorSimulado.DANFE_SIMULADA, r.urlDanfe());
		assertEquals(EmissorSimulado.SERIE, r.serie());
		assertEquals(44, r.chaveAcesso().length());
		assertTrue(r.chaveAcesso().startsWith("00"), "UF 00 não existe: a chave nunca vale na SEFAZ");
		assertTrue(r.chaveAcesso().matches("\\d{44}"));
		assertEquals(r.chaveAcesso(), e.emitir("NF-EL-1", Map.of()).chaveAcesso());
		assertEquals(r.numero(), e.emitir("NF-EL-1", Map.of()).numero());
		assertTrue(r.mensagem().contains("SIMULADA"));
	}

	@Test
	void emissorCancelaEConsultaNaoTemNada() {
		EmissorSimulado e = new EmissorSimulado();
		assertEquals(StatusNotaFiscal.CANCELADA, e.cancelar("NF-EL-1", "Erro de digitação no pedido").status());
		assertTrue(e.consultar("NF-EL-1").isEmpty());
	}

	@Test
	void clienteFocusNaoChamaRedeNoModoSimulado() {
		FocusNfeClient c = new FocusNfeClient(props(true, "simulado"));
		assertEquals(StatusNotaFiscal.AUTORIZADA, c.emitir("NF-EL-2", Map.of()).status());
		assertEquals(StatusNotaFiscal.CANCELADA, c.cancelar("NF-EL-2", "Erro de digitação no pedido").status());
		assertTrue(c.consultar("NF-EL-2").isEmpty());
	}

	@Test
	void cpfMascaradoNaPaginaDaNota() {
		assertEquals("***.456.789-**", NotaFiscalService.mascararCpf("123.456.789-01"));
		assertEquals("", NotaFiscalService.mascararCpf(null));
		assertEquals("", NotaFiscalService.mascararCpf("123"));
	}
}
