package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.FormaPagamento;

/**
 * Monta o JSON da NF-e no formato da API v2 do Focus NFe e confere, ANTES de enviar, tudo o que a loja consegue
 * conferir (CPF, endereço, NCM, valores). Nunca preenche dado fiscal por conta própria: o que falta vira problema.
 *
 * Premissas (confirmar com o contador): venda a consumidor final pessoa física, não contribuinte de ICMS,
 * pela internet, frete por conta do emitente (modalidade 0), emitente do Simples Nacional.
 */
public final class NfePayloadBuilder {

	private NfePayloadBuilder() {
	}

	/** Lista o que impede a emissão (vazia = pode emitir). */
	public static List<String> problemas(DadosNota d, FiscalProperties p) {
		List<String> erros = new ArrayList<>();
		if (!p.configurado()) {
			erros.add("A emissão fiscal não está configurada (fiscal.enabled, token, CNPJ e UF do emitente).");
		}
		if (vazio(d.nome())) {
			erros.add("Falta o nome do destinatário.");
		}
		if (!cpfValido(digitos(d.cpf()))) {
			erros.add("O CPF do cliente está ausente ou inválido (a NF-e exige CPF do destinatário).");
		}
		if (digitos(d.cep()).length() != 8 || vazio(d.logradouro()) || vazio(d.numero()) || vazio(d.bairro())
				|| vazio(d.municipio()) || d.uf() == null || d.uf().length() != 2) {
			erros.add("O endereço do pedido está incompleto (CEP, rua, número, bairro, cidade e UF).");
		}
		if (d.itens().isEmpty()) {
			erros.add("O pedido não tem itens.");
		}
		d.itens().stream().filter(i -> p.ncmDe(i.categoria()).isEmpty()).map(i -> i.categoria() == null ? "(sem categoria)" : i.categoria())
				.distinct().forEach(c -> erros.add("Falta o NCM da categoria " + c
						+ " (fiscal.ncm-por-categoria." + c + " ou fiscal.ncm-padrao). Confirme o NCM com o contador."));
		BigDecimal subtotal = subtotal(d);
		if (d.valorPago().add(d.cashbackUsado()).compareTo(subtotal.subtract(d.desconto()).add(d.frete())) != 0) {
			erros.add("Os valores do pedido não fecham (itens - desconto + frete difere do total pago + carteira).");
		}
		return erros;
	}

	public static Map<String, Object> montar(DadosNota d, FiscalProperties p) {
		boolean interna = p.ufEmitente().equalsIgnoreCase(d.uf());
		String cfop = interna ? p.cfopInterno() : p.cfopInterestadual();
		BigDecimal subtotal = subtotal(d);
		BigDecimal frete = d.frete().setScale(2, RoundingMode.HALF_UP);

		Map<String, Object> n = new LinkedHashMap<>();
		n.put("natureza_operacao", p.naturezaOperacao());
		n.put("data_emissao", d.emissao().withNano(0).toString());
		n.put("data_entrada_saida", d.emissao().withNano(0).toString());
		n.put("tipo_documento", "1");
		n.put("local_destino", interna ? "1" : "2");
		n.put("finalidade_emissao", "1");
		n.put("consumidor_final", "1");
		n.put("presenca_comprador", "2");
		n.put("modalidade_frete", "0");
		n.put("cnpj_emitente", p.cnpjEmitente());

		n.put("nome_destinatario", p.homologacao() ? FiscalProperties.NOME_HOMOLOGACAO : limitar(d.nome(), 60));
		n.put("cpf_destinatario", digitos(d.cpf()));
		if (digitos(d.telefone()).length() >= 10) {
			n.put("telefone_destinatario", digitos(d.telefone()));
		}
		if (!vazio(d.email()) && d.email().contains("@")) {
			n.put("email_destinatario", d.email().trim());
		}
		n.put("logradouro_destinatario", limitar(d.logradouro(), 60));
		n.put("numero_destinatario", limitar(d.numero(), 60));
		if (!vazio(d.complemento())) {
			n.put("complemento_destinatario", limitar(d.complemento(), 60));
		}
		n.put("bairro_destinatario", limitar(d.bairro(), 60));
		n.put("municipio_destinatario", limitar(d.municipio(), 60));
		n.put("uf_destinatario", d.uf().toUpperCase());
		n.put("cep_destinatario", digitos(d.cep()));
		n.put("pais_destinatario", "Brasil");
		n.put("indicador_inscricao_estadual_destinatario", "9");

		n.put("valor_produtos", dinheiro(subtotal));
		n.put("valor_frete", dinheiro(frete));
		BigDecimal desconto = d.desconto().setScale(2, RoundingMode.HALF_UP);
		if (desconto.signum() > 0) {
			n.put("valor_desconto", dinheiro(desconto));
		}
		n.put("valor_total", dinheiro(subtotal.subtract(desconto).add(frete)));

		List<Map<String, Object>> pagamentos = new ArrayList<>();
		if (d.valorPago().signum() > 0) {
			pagamentos.add(pagamento(codigoPagamento(d.forma()), d.valorPago()));
		}
		if (d.cashbackUsado().signum() > 0) {
			pagamentos.add(pagamento("05", d.cashbackUsado())); // crédito da loja (carteira/cashback)
		}
		n.put("formas_pagamento", pagamentos);

		List<Map<String, Object>> itens = new ArrayList<>();
		BigDecimal freteRestante = frete;
		BigDecimal descontoRestante = desconto;
		for (int i = 0; i < d.itens().size(); i++) {
			DadosNota.Item it = d.itens().get(i);
			BigDecimal freteItem = i == d.itens().size() - 1 ? freteRestante
					: subtotal.signum() == 0 ? BigDecimal.ZERO
							: frete.multiply(it.total()).divide(subtotal, 2, RoundingMode.HALF_DOWN);
			freteRestante = freteRestante.subtract(freteItem);
			BigDecimal descontoItem = i == d.itens().size() - 1 ? descontoRestante
					: subtotal.signum() == 0 ? BigDecimal.ZERO
							: desconto.multiply(it.total()).divide(subtotal, 2, RoundingMode.HALF_DOWN);
			descontoRestante = descontoRestante.subtract(descontoItem);
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("numero_item", String.valueOf(i + 1));
			m.put("codigo_produto", limitar(it.codigo(), 60));
			m.put("descricao", limitar(it.descricao(), 120));
			m.put("codigo_ncm", p.ncmDe(it.categoria()));
			m.put("cfop", cfop);
			m.put("unidade_comercial", "UN");
			m.put("quantidade_comercial", String.valueOf(it.quantidade()));
			m.put("valor_unitario_comercial", dinheiro(it.valorUnitario()));
			m.put("valor_bruto", dinheiro(it.total()));
			m.put("unidade_tributavel", "UN");
			m.put("quantidade_tributavel", String.valueOf(it.quantidade()));
			m.put("valor_unitario_tributavel", dinheiro(it.valorUnitario()));
			m.put("valor_frete", dinheiro(freteItem));
			if (descontoItem.signum() > 0) {
				m.put("valor_desconto", dinheiro(descontoItem));
			}
			m.put("icms_origem", p.icmsOrigem());
			m.put("icms_situacao_tributaria", p.icmsSituacaoTributaria());
			m.put("pis_situacao_tributaria", p.pisSituacaoTributaria());
			m.put("cofins_situacao_tributaria", p.cofinsSituacaoTributaria());
			m.put("inclui_no_total", "1");
			itens.add(m);
		}
		n.put("items", itens);
		return n;
	}

	/** Código de meio de pagamento da NF-e: 17 Pix, 03 cartão de crédito, 15 boleto. */
	static String codigoPagamento(FormaPagamento f) {
		if (f == null) {
			return "99";
		}
		return switch (f) {
			case PIX -> "17";
			case CARTAO -> "03";
			case BOLETO -> "15";
		};
	}

	private static Map<String, Object> pagamento(String forma, BigDecimal valor) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("forma_pagamento", forma);
		m.put("valor_pagamento", dinheiro(valor));
		return m;
	}

	private static BigDecimal subtotal(DadosNota d) {
		return d.itens().stream().map(DadosNota.Item::total).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(2, RoundingMode.HALF_UP);
	}

	static String dinheiro(BigDecimal v) {
		return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	private static String limitar(String s, int max) {
		String t = s == null ? "" : s.trim();
		return t.length() > max ? t.substring(0, max) : t;
	}

	private static String digitos(String s) {
		return s == null ? "" : s.replaceAll("\\D", "");
	}

	private static boolean vazio(String s) {
		return s == null || s.isBlank();
	}

	/** Dígitos verificadores do CPF. */
	static boolean cpfValido(String cpf) {
		if (cpf == null || !cpf.matches("\\d{11}") || cpf.chars().distinct().count() == 1) {
			return false;
		}
		int soma = 0;
		for (int i = 0; i < 9; i++) soma += (cpf.charAt(i) - '0') * (10 - i);
		int d1 = 11 - (soma % 11);
		if (d1 >= 10) d1 = 0;
		if (d1 != cpf.charAt(9) - '0') return false;
		soma = 0;
		for (int i = 0; i < 10; i++) soma += (cpf.charAt(i) - '0') * (11 - i);
		int d2 = 11 - (soma % 11);
		if (d2 >= 10) d2 = 0;
		return d2 == cpf.charAt(10) - '0';
	}
}
