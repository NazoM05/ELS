package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.example.nazomocambique.model.Campanha;
import com.example.nazomocambique.model.RegrasFrete;

/**
 * Troca, nos textos editáveis da loja, os marcadores pelos valores configurados no painel, para que avisos e textos
 * nunca contradigam a regra real:
 *   {freteSul}     mínimo para frete grátis no Sul        (Configurações › Frete e entrega)
 *   {freteDemais}  mínimo para frete grátis nos demais estados
 *   {freteFixo}    frete fixo abaixo do mínimo
 *   {parcelas}     parcelamento sem juros anunciado         (Configurações › Recursos e acessibilidade)
 * Com parcelamento 1 (desligado), o texto que fala de {parcelas} fica vazio e some do site.
 */
public final class TextosDinamicos {

	private static final Pattern REDE = Pattern.compile("https://[^\\s\"'<>]{3,300}");
	private static final Pattern NAO_DIGITO = Pattern.compile("\\D");

	private TextosDinamicos() {
	}

	/** A campanha com {parcelas}, {freteSul}... trocados no selo, nos títulos, no texto e no botão (carrossel, banner e faixa). */
	public static Campanha aplicar(Campanha c, RegrasFrete regras, int parcelas) {
		if (c == null) {
			return null;
		}
		return new Campanha(c.id(), c.slug(), c.nome(), aplicar(c.titulo1(), regras, parcelas), aplicar(c.titulo2(), regras, parcelas),
				aplicar(c.selo(), regras, parcelas), aplicar(c.texto(), regras, parcelas), aplicar(c.botao(), regras, parcelas),
				c.acento(), c.imagem(), c.alt(), c.produtos(), c.inicio(), c.fim(), c.ativa(), c.noCarrossel(), c.fixa());
	}

	public static String aplicar(String texto, RegrasFrete regras, int parcelas) {
		if (texto == null || texto.indexOf('{') < 0) {
			return texto;
		}
		if (texto.contains("{parcelas}") && parcelas <= 1) {
			return "";
		}
		return texto.replace("{freteSul}", reais(regras.gratisSul()))
				.replace("{freteDemais}", reais(regras.gratisDemais()))
				.replace("{freteFixo}", reais(regras.valorPadrao()))
				.replace("{parcelas}", String.valueOf(parcelas));
	}

	public static Map<String, String> aplicar(Map<String, String> textos, RegrasFrete regras, int parcelas) {
		Map<String, String> saida = new LinkedHashMap<>();
		textos.forEach((k, v) -> saida.put(k, aplicar(v, regras, parcelas)));
		return saida;
	}

	/** Avisos da barra do topo já com os valores, sem os que ficaram vazios. */
	public static List<String> anuncios(List<String> avisos, RegrasFrete regras, int parcelas) {
		List<String> saida = new ArrayList<>();
		for (String a : avisos) {
			String t = aplicar(a, regras, parcelas);
			if (t != null && !t.isBlank()) {
				saida.add(t);
			}
		}
		return saida;
	}

	/** "R$ 99" quando é valor redondo, senão "R$ 19,90". */
	public static String reais(BigDecimal valor) {
		BigDecimal v = valor.setScale(2, RoundingMode.HALF_UP);
		if (v.stripTrailingZeros().scale() <= 0) {
			return "R$ " + v.setScale(0, RoundingMode.UNNECESSARY).toPlainString();
		}
		return "R$ " + v.toPlainString().replace('.', ',');
	}

	/** Endereço de rede social aceito só se começar com https:// (nada de javascript: ou links relativos). */
	public static String linkRede(String valor) {
		if (valor == null) {
			return null;
		}
		String t = valor.trim();
		return REDE.matcher(t).matches() ? t : null;
	}

	/** Link do WhatsApp (wa.me) a partir do número com DDD; sem o 55, ele é colocado. Inválido = null. */
	public static String linkWhatsapp(String numero) {
		if (numero == null) {
			return null;
		}
		String d = NAO_DIGITO.matcher(numero).replaceAll("");
		if (d.length() == 10 || d.length() == 11) {
			d = "55" + d;
		}
		return d.length() >= 12 && d.length() <= 13 ? "https://wa.me/" + d : null;
	}
}
