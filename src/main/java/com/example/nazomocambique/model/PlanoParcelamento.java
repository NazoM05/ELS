package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Parcelamento no cartão de crédito: até {@code semJurosAte} vezes sem juros e, acima disso, juros compostos ao mês
 * (tabela Price) até o máximo. Cada parcela precisa ter pelo menos {@link #PARCELA_MINIMA}.
 *
 * <p>Sem juros, o total cobrado é o próprio valor do pedido (o Asaas divide e acerta os centavos na última parcela).
 * Com juros, a parcela é arredondada para cima no centavo e o total cobrado é parcela × vezes.
 */
public final class PlanoParcelamento {

	public static final BigDecimal PARCELA_MINIMA = new BigDecimal("5.00");

	/** Uma linha do seletor: "3x de R$ 33,33 sem juros" ou "6x de R$ 17,85 (total R$ 107,10)". */
	public record Opcao(int vezes, BigDecimal valorParcela, BigDecimal total, boolean comJuros) {
		public String rotulo() {
			if (vezes == 1) return "1x de " + moeda(total) + " (à vista)";
			return vezes + "x de " + moeda(valorParcela) + (comJuros ? " (total " + moeda(total) + ")" : " sem juros");
		}
	}

	private PlanoParcelamento() {
	}

	public static List<Opcao> opcoes(BigDecimal valor, int semJurosAte, BigDecimal jurosMensalPct, int maximo) {
		List<Opcao> lista = new ArrayList<>();
		if (valor == null || valor.signum() <= 0) return lista;
		BigDecimal v = valor.setScale(2, RoundingMode.HALF_UP);
		lista.add(new Opcao(1, v, v, false));
		for (int n = 2; n <= maximo; n++) {
			Opcao o = calcular(v, n, semJurosAte, jurosMensalPct);
			if (o.valorParcela().compareTo(PARCELA_MINIMA) < 0) break;
			lista.add(o);
		}
		return lista;
	}

	/** A opção escolhida, se ela existir para esse valor (vezes fora da lista = vazio). */
	public static Optional<Opcao> opcao(BigDecimal valor, int vezes, int semJurosAte, BigDecimal jurosMensalPct, int maximo) {
		return opcoes(valor, semJurosAte, jurosMensalPct, maximo).stream().filter(o -> o.vezes() == vezes).findFirst();
	}

	static Opcao calcular(BigDecimal v, int n, int semJurosAte, BigDecimal jurosMensalPct) {
		boolean semJuros = n <= semJurosAte || jurosMensalPct == null || jurosMensalPct.signum() <= 0;
		if (semJuros) {
			return new Opcao(n, v.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP), v, false);
		}
		MathContext mc = MathContext.DECIMAL64;
		BigDecimal i = jurosMensalPct.divide(new BigDecimal("100"), mc);
		BigDecimal fator = BigDecimal.ONE.add(i).pow(n, mc);
		// PMT = PV * i * (1+i)^n / ((1+i)^n - 1)
		BigDecimal pmt = v.multiply(i, mc).multiply(fator, mc).divide(fator.subtract(BigDecimal.ONE), mc)
				.setScale(2, RoundingMode.CEILING);
		return new Opcao(n, pmt, pmt.multiply(BigDecimal.valueOf(n)).setScale(2, RoundingMode.HALF_UP), true);
	}

	static String moeda(BigDecimal valor) {
		String s = valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
		String[] partes = s.split("\\.");
		StringBuilder inteiro = new StringBuilder(partes[0]);
		for (int k = inteiro.length() - 3; k > 0; k -= 3) inteiro.insert(k, '.');
		return "R$ " + inteiro + "," + partes[1];
	}
}
