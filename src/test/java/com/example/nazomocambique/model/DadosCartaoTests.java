package com.example.nazomocambique.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Validação dos dados de cartão digitados no checkout (sem Spring, sem rede). */
class DadosCartaoTests {

	// Número de teste padrão (Visa) que passa no algoritmo de Luhn
	private static final String VISA_TESTE = "4111 1111 1111 1111";

	@Test
	void cartaoValidoNaoTemErros() {
		DadosCartao c = DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "12/99", "123");
		assertTrue(c.validar().isEmpty());
		assertEquals("4111111111111111", c.numero());
		assertEquals("12", c.mesValidade());
		assertEquals("2099", c.anoValidade());
	}

	@Test
	void validadeComQuatroDigitosNoAnoTambemEhAceita() {
		DadosCartao c = DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "01/2099", "1234");
		assertTrue(c.validar().isEmpty());
		assertEquals("2099", c.anoValidade());
	}

	@Test
	void numeroComDigitoErradoOuCurtoEhRecusado() {
		assertTrue(DadosCartao.deFormulario("Maria Silva", "4111 1111 1111 1112", "12/99", "123").validar().containsKey("cartaoNumero"));
		assertTrue(DadosCartao.deFormulario("Maria Silva", "4111", "12/99", "123").validar().containsKey("cartaoNumero"));
		assertTrue(DadosCartao.deFormulario("Maria Silva", "", "12/99", "123").validar().containsKey("cartaoNumero"));
	}

	@Test
	void validadeVencidaOuImpossivelEhRecusada() {
		assertTrue(DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "01/20", "123").validar().containsKey("cartaoValidade"));
		assertTrue(DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "13/99", "123").validar().containsKey("cartaoValidade"));
		assertTrue(DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "00/99", "123").validar().containsKey("cartaoValidade"));
		assertTrue(DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "", "123").validar().containsKey("cartaoValidade"));
	}

	@Test
	void nomeECvvObrigatorios() {
		var erros = DadosCartao.deFormulario(" ", VISA_TESTE, "12/99", "12").validar();
		assertTrue(erros.containsKey("cartaoNome"));
		assertTrue(erros.containsKey("cartaoCvv"));
		assertEquals(2, erros.size());
	}

	@Test
	void toStringNaoVazaNumeroNemCvv() {
		String texto = DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "12/99", "987").toString();
		assertTrue(texto.contains("1111"));
		assertFalse(texto.contains("4111"));
		assertFalse(texto.contains("987"));
		assertFalse(texto.contains("Maria"));
	}

	@Test
	void bandeiraEhReconhecidaPeloInicioDoNumero() {
		assertEquals("Visa", DadosCartao.deFormulario("Maria Silva", VISA_TESTE, "12/99", "123").bandeira());
		assertEquals("Mastercard", DadosCartao.deFormulario("Maria Silva", "5555 5555 5555 4444", "12/99", "123").bandeira());
		assertEquals("Amex", DadosCartao.deFormulario("Maria Silva", "3782 822463 10005", "12/99", "1234").bandeira());
		assertEquals("", DadosCartao.deFormulario("Maria Silva", "9999 9999 9999 9995", "12/99", "123").bandeira());
	}
}
