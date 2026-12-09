package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Frete grátis e frete fixo da loja (Configurações > Frete e entrega).
 *
 * @param gratisSul    subtotal mínimo para frete grátis no Sul (PR, SC, RS)
 * @param gratisDemais subtotal mínimo para frete grátis nos demais estados
 * @param valorPadrao  frete fixo cobrado abaixo do mínimo quando não há cotação (Correios/Melhor Envio)
 */
public record RegrasFrete(BigDecimal gratisSul, BigDecimal gratisDemais, BigDecimal valorPadrao) {

	public static final RegrasFrete PADRAO = new RegrasFrete(new BigDecimal("99.00"), new BigDecimal("250.00"),
			new BigDecimal("19.90"));

	public RegrasFrete {
		gratisSul = dinheiro(gratisSul, new BigDecimal("99.00"));
		gratisDemais = dinheiro(gratisDemais, new BigDecimal("250.00"));
		valorPadrao = dinheiro(valorPadrao, new BigDecimal("19.90"));
	}

	private static BigDecimal dinheiro(BigDecimal v, BigDecimal padrao) {
		return (v == null || v.signum() < 0 ? padrao : v).setScale(2, RoundingMode.HALF_UP);
	}
}
