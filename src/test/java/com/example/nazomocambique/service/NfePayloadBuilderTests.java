package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.FormaPagamento;

/** Montagem e conferência do JSON da NF-e (Java puro, sem banco nem rede). CPF e CNPJ abaixo são fictícios. */
class NfePayloadBuilderTests {

	private static FiscalProperties props(String ambiente, String ncmPadrao) {
		return new FiscalProperties(true, ambiente, null, "token-teste", null, "12345678000199", "RS", null, null, null,
				null, null, null, null, ncmPadrao, Map.of());
	}

	private static DadosNota dados(String uf, String cpf, BigDecimal frete, BigDecimal pago, BigDecimal cashback) {
		return new DadosNota("NF-EL-1", OffsetDateTime.parse("2026-11-30T10:00:00-03:00"), "Maria Teste", cpf, "51999999999",
				"maria@teste.com", "90010000", "Rua A", "10", "", "Centro", "Porto Alegre", uf,
				List.of(new DadosNota.Item("P1", "Camiseta - Tam. M", "CAMISETA", 2, new BigDecimal("50.00")),
						new DadosNota.Item("P2", "Calça - Tam. 40", "CALCA", 1, new BigDecimal("100.00"))),
				frete, pago, cashback, FormaPagamento.PIX);
	}

	@Test
	void notaValidaNaoTemProblemas() {
		assertTrue(NfePayloadBuilder.problemas(dados("RS", "52998224725", new BigDecimal("10.00"), new BigDecimal("210.00"),
				BigDecimal.ZERO), props("homologacao", "61091000")).isEmpty());
	}

	@Test
	void semNcmOuCpfInvalidoBloqueia() {
		List<String> p = NfePayloadBuilder.problemas(
				dados("RS", "11111111111", BigDecimal.ZERO, new BigDecimal("200.00"), BigDecimal.ZERO), props("homologacao", ""));
		assertTrue(p.stream().anyMatch(s -> s.contains("NCM da categoria CAMISETA")));
		assertTrue(p.stream().anyMatch(s -> s.contains("CPF")));
	}

	@Test
	@SuppressWarnings("unchecked")
	void descontoDeCupomEntraNaNotaEFechaOTotal() {
		DadosNota base = dados("RS", "52998224725", new BigDecimal("10.00"), new BigDecimal("190.00"), BigDecimal.ZERO);
		DadosNota d = new DadosNota(base.referencia(), base.emissao(), base.nome(), base.cpf(), base.telefone(), base.email(),
				base.cep(), base.logradouro(), base.numero(), base.complemento(), base.bairro(), base.municipio(), base.uf(),
				base.itens(), base.frete(), base.valorPago(), base.cashbackUsado(), base.forma(), new BigDecimal("20.00"));
		assertTrue(NfePayloadBuilder.problemas(d, props("homologacao", "61091000")).isEmpty());
		Map<String, Object> n = NfePayloadBuilder.montar(d, props("homologacao", "61091000"));
		assertEquals("20.00", n.get("valor_desconto"));
		assertEquals("190.00", n.get("valor_total"));
		BigDecimal soma = ((List<Map<String, Object>>) n.get("items")).stream()
				.map(i -> new BigDecimal((String) i.getOrDefault("valor_desconto", "0"))).reduce(BigDecimal.ZERO, BigDecimal::add);
		assertEquals(0, soma.compareTo(new BigDecimal("20.00")), "desconto rateado entre os itens soma o total");
	}

	@Test
	void valoresQueNaoFecham() {
		assertFalse(NfePayloadBuilder.problemas(dados("RS", "52998224725", BigDecimal.ZERO, new BigDecimal("199.00"),
				BigDecimal.ZERO), props("homologacao", "61091000")).isEmpty());
	}

	@Test
	@SuppressWarnings("unchecked")
	void freteRateadoFechaComOTotalECfopMudaNoInterestadual() {
		DadosNota d = dados("SP", "52998224725", new BigDecimal("10.00"), new BigDecimal("200.00"), new BigDecimal("10.00"));
		Map<String, Object> n = NfePayloadBuilder.montar(d, props("homologacao", "61091000"));
		assertEquals("2", n.get("local_destino"));
		assertEquals("210.00", n.get("valor_total"));
		List<Map<String, Object>> itens = (List<Map<String, Object>>) n.get("items");
		assertEquals("6102", itens.get(0).get("cfop"));
		BigDecimal soma = itens.stream().map(i -> new BigDecimal((String) i.get("valor_frete"))).reduce(BigDecimal.ZERO, BigDecimal::add);
		assertEquals(0, soma.compareTo(new BigDecimal("10.00")));
		List<Map<String, Object>> pg = (List<Map<String, Object>>) n.get("formas_pagamento");
		assertEquals("17", pg.get(0).get("forma_pagamento"));
		assertEquals("05", pg.get(1).get("forma_pagamento"));
	}

	@Test
	void homologacaoUsaONomeObrigatorioEProducaoOReal() {
		DadosNota d = dados("RS", "52998224725", BigDecimal.ZERO, new BigDecimal("200.00"), BigDecimal.ZERO);
		assertEquals(FiscalProperties.NOME_HOMOLOGACAO, NfePayloadBuilder.montar(d, props("homologacao", "61091000")).get("nome_destinatario"));
		assertEquals("Maria Teste", NfePayloadBuilder.montar(d, props("producao", "61091000")).get("nome_destinatario"));
		assertEquals("1", NfePayloadBuilder.montar(d, props("producao", "61091000")).get("local_destino"));
	}

	@Test
	void ambienteSoViraProducaoSeForExplicito() {
		assertTrue(props("qualquer", "").homologacao());
		assertEquals("https://homologacao.focusnfe.com.br", props("homologacao", "").baseUrl());
		assertEquals("https://api.focusnfe.com.br", props("producao", "").baseUrl());
	}
}
