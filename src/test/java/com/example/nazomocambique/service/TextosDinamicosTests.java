package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.model.RegrasFrete;

/** Marcadores dos textos editáveis trocados pelos valores do painel. */
class TextosDinamicosTests {

	private static final RegrasFrete REGRAS = new RegrasFrete(new BigDecimal("150.00"), new BigDecimal("299.90"),
			new BigDecimal("19.90"));

	@Test
	void trocaFreteEParcelas() {
		assertEquals("Frete grátis a partir de R$ 150 no Sul e R$ 299,90 no resto; fixo R$ 19,90. Até 4x.",
				TextosDinamicos.aplicar("Frete grátis a partir de {freteSul} no Sul e {freteDemais} no resto; fixo {freteFixo}. Até {parcelas}x.",
						REGRAS, 4));
		assertEquals("Sem marcador", TextosDinamicos.aplicar("Sem marcador", REGRAS, 4));
	}

	@Test
	void parcelamentoDesligadoEscondeOTextoQueFalaDeParcelas() {
		assertEquals("", TextosDinamicos.aplicar("Parcele em até {parcelas}x sem juros", REGRAS, 1));
		assertEquals(List.of("Frete grátis a partir de R$ 150"),
				TextosDinamicos.anuncios(List.of("Frete grátis a partir de {freteSul}", "Parcele em até {parcelas}x", " "), REGRAS, 1));
	}

	@Test
	void linksDasRedesSoAceitamHttps() {
		assertEquals("https://instagram.com/nazo", TextosDinamicos.linkRede(" https://instagram.com/nazo "));
		assertNull(TextosDinamicos.linkRede("javascript:alert(1)"));
		assertNull(TextosDinamicos.linkRede("http://instagram.com/nazo"));
		assertNull(TextosDinamicos.linkRede("https://x.com/\"onmouseover=alert(1)"));
		assertNull(TextosDinamicos.linkRede(""));
	}

	@Test
	void whatsappViraLinkWaMe() {
		assertEquals("https://wa.me/5551999998888", TextosDinamicos.linkWhatsapp("(51) 99999-8888"));
		assertEquals("https://wa.me/5551999998888", TextosDinamicos.linkWhatsapp("+55 51 99999-8888"));
		assertNull(TextosDinamicos.linkWhatsapp("1234"));
		assertNull(TextosDinamicos.linkWhatsapp(""));
	}
}
