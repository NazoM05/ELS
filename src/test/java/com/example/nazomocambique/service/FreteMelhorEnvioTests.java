package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.model.OpcaoFrete;
import com.example.nazomocambique.model.Pacote;
import com.example.nazomocambique.service.CotacaoMelhorEnvio.ServicoEnvio;

class FreteMelhorEnvioTests {

	private static final Pacote PACOTE = new Pacote(500, 30, 22, 5);

	@TempDir
	Path pasta;

	/** Falsa API: devolve a lista pronta (ou falha). */
	private static CotacaoMelhorEnvio api(boolean token, List<ServicoEnvio> servicos) {
		return new CotacaoMelhorEnvio() {
			public boolean configurado() { return token; }
			public List<ServicoEnvio> cotar(String amb, String o, String d, Pacote p, BigDecimal v) {
				if (servicos == null) {
					throw new MelhorEnvioIndisponivelException("fora do ar");
				}
				return servicos;
			}
		};
	}

	private static final List<ServicoEnvio> RESPOSTA = List.of(
			new ServicoEnvio(1, "PAC", "Correios", new BigDecimal("30.00"), 6),
			new ServicoEnvio(2, "SEDEX", "Correios", new BigDecimal("52.00"), 2),
			new ServicoEnvio(3, ".Package", "Jadlog", new BigDecimal("24.50"), 5),
			new ServicoEnvio(9, "Qualquer", "Transportadora Desconhecida", new BigDecimal("10.00"), 3));

	private FreteConfigService config(FreteConfig cfg) throws IOException {
		FreteConfigService s = new FreteConfigService(pasta.resolve("frete.properties"));
		s.salvar(cfg);
		return s;
	}

	private FreteService servico(FreteConfigService cfg, CotacaoMelhorEnvio api) {
		return new FreteService(new PrazoEntregaService(), cfg, api);
	}

	private static FreteConfig ligado(Set<String> transp, String acrescimo, int dias) {
		return new FreteConfig(true, "sandbox", "90010000", transp, new BigDecimal(acrescimo), dias);
	}

	@Test
	void listaSoAsTransportadorasLigadasOrdenadasPorPreco() throws IOException {
		FreteService fs = servico(config(ligado(Set.of("correios", "jadlog"), "0", 0)), api(true, RESPOSTA));
		List<OpcaoFrete> o = fs.cotar("01310-100", "SP", new BigDecimal("80.00"), PACOTE);
		assertEquals(List.of("ME-3", "ME-1", "ME-2"), o.stream().map(OpcaoFrete::codigo).toList());
		assertEquals("Jadlog .Package", o.get(0).nome());
		assertEquals("Correios PAC", o.get(1).nome());
		assertEquals("MELHOR_ENVIO", o.get(0).origem());
	}

	@Test
	void desligarUmaTransportadoraTiraAsOpcoesDela() throws IOException {
		FreteService fs = servico(config(ligado(Set.of("correios"), "0", 0)), api(true, RESPOSTA));
		List<OpcaoFrete> o = fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE);
		assertEquals(List.of("ME-1", "ME-2"), o.stream().map(OpcaoFrete::codigo).toList());
	}

	@Test
	void acrescimoEDiasExtrasEntramNaOpcao() throws IOException {
		FreteService fs = servico(config(ligado(Set.of("jadlog"), "3.50", 2)), api(true, RESPOSTA));
		OpcaoFrete o = fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE).get(0);
		assertEquals(new BigDecimal("28.00"), o.valor());
		assertEquals(7, o.prazoDias());
	}

	@Test
	void freteGratisCobreAMaisBarata() throws IOException {
		FreteService fs = servico(config(ligado(Set.of("correios", "jadlog"), "0", 0)), api(true, RESPOSTA));
		List<OpcaoFrete> o = fs.cotar("90010000", "RS", new BigDecimal("120.00"), PACOTE); // Sul: grátis a partir de 99
		assertTrue(o.get(0).gratis());
		assertEquals(0, o.get(0).valor().signum());
		assertFalse(o.get(1).gratis());
	}

	@Test
	void semTokenDesligadoOuForaDoArVoltaParaOFreteDeReserva() throws IOException {
		BigDecimal sub = new BigDecimal("80.00");
		assertEquals("PADRAO", servico(config(ligado(Set.of("correios"), "0", 0)), api(false, RESPOSTA))
				.cotar("01310100", "SP", sub, PACOTE).get(0).codigo());
		assertEquals("PADRAO", servico(config(ligado(Set.of("correios"), "0", 0)), api(true, null))
				.cotar("01310100", "SP", sub, PACOTE).get(0).codigo());
		assertEquals("PADRAO", servico(config(FreteConfig.padrao()), api(true, RESPOSTA))
				.cotar("01310100", "SP", sub, PACOTE).get(0).codigo());
		// todas as transportadoras desligadas: não deixa o checkout sem frete
		assertEquals("PADRAO", servico(config(ligado(Set.of(), "0", 0)), api(true, RESPOSTA))
				.cotar("01310100", "SP", sub, PACOTE).get(0).codigo());
	}

	@Test
	void semCepDeOrigemNaoCota() throws IOException {
		FreteConfigService cfg = config(new FreteConfig(true, "sandbox", "", Set.of("correios"), BigDecimal.ZERO, 0));
		assertEquals("PADRAO", servico(cfg, api(true, RESPOSTA)).cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE)
				.get(0).codigo());
	}

	@Test
	void entregaPadraoTemFreteGratisNoSulAcimaDoMinimo() throws IOException {
		FreteService fs = servico(config(FreteConfig.padrao()), api(false, RESPOSTA));
		OpcaoFrete o = fs.cotar("90010000", "RS", new BigDecimal("120.00"), PACOTE).get(0);
		assertEquals("Entrega padrão", o.nome());
		assertTrue(o.gratis());
		assertTrue(fs.cotar("", "", new BigDecimal("120.00"), PACOTE).isEmpty()); // sem estado ainda: sem opção
	}

	@Test
	void textoDaPaginaSabeQuandoOFreteEPorTransportadora() throws IOException {
		assertTrue(servico(config(ligado(Set.of("correios"), "0", 0)), api(true, RESPOSTA)).cotaPorTransportadora());
		assertFalse(servico(config(ligado(Set.of("correios"), "0", 0)), api(false, RESPOSTA)).cotaPorTransportadora());
		assertFalse(servico(config(FreteConfig.padrao()), api(true, RESPOSTA)).cotaPorTransportadora());
		assertFalse(servico(config(new FreteConfig(true, "sandbox", "", Set.of("correios"), BigDecimal.ZERO, 0)),
				api(true, RESPOSTA)).cotaPorTransportadora());
	}

	@Test
	void escolherPegaOCodigoOuAMaisBarata() throws IOException {
		List<OpcaoFrete> o = servico(config(ligado(Set.of("correios", "jadlog"), "0", 0)), api(true, RESPOSTA))
				.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE);
		assertEquals("ME-2", FreteService.escolher(o, "ME-2").orElseThrow().codigo());
		assertEquals("ME-3", FreteService.escolher(o, "inexistente").orElseThrow().codigo());
	}

	// ---------------------------------------------------------------- configuração

	@Test
	void configuracaoPersisteERecarrega() throws IOException {
		Path arq = pasta.resolve("frete.properties");
		FreteConfigService a = new FreteConfigService(arq);
		a.salvar(new FreteConfig(true, "producao", "90010-000", Set.of("correios", "xpto"), new BigDecimal("2.5"), 3));
		FreteConfigService b = new FreteConfigService(arq);
		b.carregar();
		FreteConfig c = b.obter();
		assertTrue(c.melhorEnvio());
		assertEquals("producao", c.ambiente());
		assertEquals("90010000", c.cepOrigem());
		assertEquals(Set.of("correios"), c.transportadoras()); // "xpto" não existe
		assertEquals(new BigDecimal("2.50"), c.acrescimo());
		assertEquals(3, c.diasExtras());
		b.restaurarPadrao();
		assertFalse(b.obter().melhorEnvio());
		assertFalse(Files.exists(arq));
	}

	@Test
	void freteGratisEditavelValeNoCheckoutEVoltaAoPadrao() throws IOException {
		Path arq = pasta.resolve("frete-gratis.properties");
		FreteConfigService a = new FreteConfigService(arq);
		try {
			a.salvar(FreteConfig.padrao(), new com.example.nazomocambique.model.RegrasFrete(new BigDecimal("150"),
					new BigDecimal("300"), new BigDecimal("25")));
			assertEquals(new BigDecimal("150.00"), PedidoService.minimoFreteGratis("RS"));
			assertEquals(new BigDecimal("25.00"), PedidoService.calcularFrete(new BigDecimal("149.99"), "SC"));
			assertEquals(0, PedidoService.calcularFrete(new BigDecimal("300.00"), "BA").signum());

			FreteConfigService b = new FreteConfigService(arq);
			b.carregar(); // reinício do servidor: valores voltam do arquivo
			assertEquals(new BigDecimal("300.00"), b.regras().gratisDemais());
			assertEquals(new BigDecimal("300.00"), PedidoService.minimoFreteGratis("BA"));

			assertThrows(IllegalArgumentException.class, () -> b.salvar(FreteConfig.padrao(),
					new com.example.nazomocambique.model.RegrasFrete(new BigDecimal("99"), new BigDecimal("250"), new BigDecimal("900"))));
			assertEquals(new BigDecimal("25.00"), b.regras().valorPadrao(), "valor recusado não fica valendo");
		} finally {
			a.restaurarPadrao();
		}
		assertEquals(new BigDecimal("99.00"), PedidoService.minimoFreteGratis("PR"));
	}

	@Test
	void configuracaoRecusaValoresInvalidos() {
		FreteConfigService s = new FreteConfigService(pasta.resolve("f.properties"));
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(new FreteConfig(true, "sandbox", "123", Set.of(), BigDecimal.ZERO, 0)));
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(new FreteConfig(true, "sandbox", "", Set.of(), new BigDecimal("500"), 0)));
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(new FreteConfig(true, "sandbox", "", Set.of(), BigDecimal.ZERO, 90)));
	}

	@Test
	void reconheceATransportadoraPeloNomeDaApi() {
		assertEquals("azul", FreteConfig.idDaEmpresa("Azul Cargo Express"));
		assertEquals("correios", FreteConfig.idDaEmpresa("CORREIOS"));
		assertEquals("", FreteConfig.idDaEmpresa("Outra"));
		assertEquals("", FreteConfig.idDaEmpresa(null));
	}

	// ---------------------------------------------------------------- cliente

	@Test
	void interpretaARespostaDaApiIgnorandoServicosComErro() {
		List<Map<String, Object>> resp = List.of(
				Map.of("id", 1, "name", "PAC", "price", "31.10", "custom_price", "28.90", "delivery_time", 5,
						"company", Map.of("name", "Correios")),
				Map.of("id", 2, "name", "SEDEX", "error", "Serviço indisponível", "company", Map.of("name", "Correios")),
				Map.of("id", 3, "name", ".Package", "price", "19.00", "delivery_time", 0, "company", Map.of("name", "Jadlog")),
				Map.of("id", 4, "name", "Sem preço", "company", Map.of("name", "Loggi")));
		List<ServicoEnvio> s = MelhorEnvioClient.interpretar(resp);
		assertEquals(2, s.size());
		assertEquals(new BigDecimal("28.90"), s.get(0).valor()); // preço da conta (custom_price)
		assertEquals(5, s.get(0).prazoDias());
		assertEquals(1, s.get(1).prazoDias()); // prazo mínimo 1
		assertThrows(MelhorEnvioIndisponivelException.class, () -> MelhorEnvioClient.interpretar(null));
	}

	@Test
	void corpoDaCotacaoUsaKgECentimetrosComMinimos() {
		Map<String, Object> corpo = MelhorEnvioClient.montarCorpo("90010000", "01310100", new Pacote(500, 10, 8, 1),
				new BigDecimal("80"));
		assertEquals(Map.of("postal_code", "90010000"), corpo.get("from"));
		assertEquals(Map.of("postal_code", "01310100"), corpo.get("to"));
		@SuppressWarnings("unchecked")
		Map<String, Object> pacote = (Map<String, Object>) corpo.get("package");
		assertEquals(new BigDecimal("0.500"), pacote.get("weight"));
		assertEquals(16, pacote.get("length"));
		assertEquals(11, pacote.get("width"));
		assertEquals(2, pacote.get("height"));
	}

	@Test
	void retiradaNaLojaEntraPorUltimoSemCustoENaoViraPadrao() throws IOException {
		FreteConfig cfg = new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, true, "Rua A, 10 - Centro");
		FreteService fs = servico(config(cfg), api(false, RESPOSTA));
		List<OpcaoFrete> o = fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE);
		assertEquals(List.of("PADRAO", "RETIRADA"), o.stream().map(OpcaoFrete::codigo).toList());
		assertEquals(0, o.get(1).valor().signum());
		assertEquals("PADRAO", FreteService.escolher(o, "").orElseThrow().codigo());
		assertEquals("RETIRADA", FreteService.escolher(o, "RETIRADA").orElseThrow().codigo());
		assertEquals("Rua A, 10 - Centro", fs.enderecoRetirada());
		assertTrue(fs.cotar("", "", new BigDecimal("80.00"), PACOTE).isEmpty()); // sem estado: nada, nem retirada
	}

	@Test
	void retiradaDesligadaNaoAparece() throws IOException {
		FreteService fs = servico(config(FreteConfig.padrao()), api(false, RESPOSTA));
		assertEquals(List.of("PADRAO"), fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE).stream()
				.map(OpcaoFrete::codigo).toList());
		assertEquals("", fs.enderecoRetirada());
	}

	@Test
	void retiradaExigeEnderecoESobreviveAoReinicio() throws IOException {
		FreteConfigService s = new FreteConfigService(pasta.resolve("frete.properties"));
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, true, "  ")));
		s.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 2, true, "Av. dos Estados, 211"));
		FreteConfigService relido = new FreteConfigService(pasta.resolve("frete.properties"));
		relido.carregar();
		assertTrue(relido.obter().retirada());
		assertEquals("Av. dos Estados, 211", relido.obter().enderecoRetirada());
		assertEquals(2, servico(relido, api(false, RESPOSTA)).cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE)
				.get(1).prazoDias());
	}

	@Test
	void planosLimitamAsFormasDeEntrega() throws IOException {
		FreteConfigService cfg = config(new FreteConfig(true, "sandbox", "90010000", Set.of("correios", "jadlog"),
				BigDecimal.ZERO, 0, false, "Rua A, 10"));
		BigDecimal sub = new BigDecimal("80.00");
		java.util.function.Function<com.example.nazomocambique.model.PlanoLoja, List<String>> codigos = plano ->
				new FreteService(new PrazoEntregaService(), cfg, api(true, RESPOSTA), plano)
						.cotar("01310100", "SP", sub, PACOTE).stream().map(OpcaoFrete::codigo).toList();
		assertEquals(List.of("ME-3", "ME-1", "ME-2"), codigos.apply(com.example.nazomocambique.model.PlanoLoja.COMPLETO));
		assertEquals(List.of("PADRAO"), codigos.apply(com.example.nazomocambique.model.PlanoLoja.INTERMEDIARIO));
		// básico: só retirada, mesmo com a chave desligada
		assertEquals(List.of("RETIRADA"), codigos.apply(com.example.nazomocambique.model.PlanoLoja.BASICO));
		assertFalse(new FreteService(new PrazoEntregaService(), cfg, api(true, RESPOSTA),
				com.example.nazomocambique.model.PlanoLoja.INTERMEDIARIO).cotaPorTransportadora());
	}

	@Test
	void planoBasicoSemEnderecoNaoTravaOCheckout() throws IOException {
		FreteService fs = new FreteService(new PrazoEntregaService(), config(FreteConfig.padrao()), api(false, RESPOSTA),
				com.example.nazomocambique.model.PlanoLoja.BASICO);
		assertEquals(List.of("PADRAO"), fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE).stream()
				.map(OpcaoFrete::codigo).toList());
	}

	@Test
	void planoDesconhecidoViraCompleto() {
		assertEquals(com.example.nazomocambique.model.PlanoLoja.COMPLETO, com.example.nazomocambique.model.PlanoLoja.de("xyz"));
		assertEquals(com.example.nazomocambique.model.PlanoLoja.BASICO, com.example.nazomocambique.model.PlanoLoja.de(" basico "));
	}

	@Test
	void planoEscolhidoNasConfiguracoesVenceOPadraoEPersiste() throws IOException {
		FreteConfigService cfg = new FreteConfigService(pasta.resolve("frete-plano.properties"));
		FreteService fs = new FreteService(new PrazoEntregaService(), cfg, api(false, RESPOSTA),
				com.example.nazomocambique.model.PlanoLoja.COMPLETO);
		assertEquals(com.example.nazomocambique.model.PlanoLoja.COMPLETO, fs.plano());
		assertThrows(IllegalArgumentException.class, () -> cfg.salvar(
				new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, false, "", "basico")));
		cfg.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, false, "Rua B, 5", "basico"));
		assertEquals(com.example.nazomocambique.model.PlanoLoja.BASICO, fs.plano());
		assertEquals(List.of("RETIRADA"), fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE).stream()
				.map(OpcaoFrete::codigo).toList());
		FreteConfigService relido = new FreteConfigService(pasta.resolve("frete-plano.properties"));
		relido.carregar();
		assertEquals("basico", relido.obter().plano());
	}

	@Test
	void uberFlashEntraNoFimComValorACombinarEPersiste() throws IOException {
		FreteConfigService cfg = new FreteConfigService(pasta.resolve("frete-uber.properties"));
		cfg.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, true, "Rua C, 1", "", true));
		FreteService fs = servico(cfg, api(false, RESPOSTA));
		List<OpcaoFrete> o = fs.cotar("01310100", "SP", new BigDecimal("80.00"), PACOTE);
		assertEquals(List.of("PADRAO", "RETIRADA", "UBER_FLASH"), o.stream().map(OpcaoFrete::codigo).toList());
		assertEquals(0, o.get(2).valor().signum());
		assertEquals("PADRAO", FreteService.escolher(o, "").orElseThrow().codigo());
		assertTrue(fs.uberFlash());
		FreteConfigService relido = new FreteConfigService(pasta.resolve("frete-uber.properties"));
		relido.carregar();
		assertTrue(relido.obter().uberFlash());
	}

	@Test
	void pedidoComUberFlashMostraACombinar() {
		com.example.nazomocambique.model.Pedido p = new com.example.nazomocambique.model.Pedido();
		p.setServicoFreteCodigo("UBER_FLASH");
		assertTrue(p.isFreteACombinar());
		p.setServicoFreteCodigo("PADRAO");
		assertFalse(p.isFreteACombinar());
	}
}
