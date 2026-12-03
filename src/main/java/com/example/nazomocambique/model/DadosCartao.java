package com.example.nazomocambique.model;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dados do cartão digitados no checkout. Existem só durante a requisição: nunca são gravados no banco, nunca
 * entram no modelo da tela (a página não os "devolve" em caso de erro) e o toString não mostra o número nem o CVV.
 */
public record DadosCartao(String nome, String numero, String mesValidade, String anoValidade, String cvv) {

	public DadosCartao {
		nome = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
		numero = somenteDigitos(numero);
		mesValidade = somenteDigitos(mesValidade);
		anoValidade = somenteDigitos(anoValidade);
		cvv = somenteDigitos(cvv);
	}

	/** Monta os dados a partir dos campos do formulário; a validade chega como "MM/AA" ou "MM/AAAA". */
	public static DadosCartao deFormulario(String nome, String numero, String validade, String cvv) {
		String digitos = somenteDigitos(validade);
		String mes = digitos.length() >= 2 ? digitos.substring(0, 2) : digitos;
		String ano = digitos.length() > 2 ? digitos.substring(2) : "";
		if (ano.length() == 2) {
			ano = "20" + ano;
		}
		return new DadosCartao(nome, numero, mes, ano, cvv);
	}

	/** Confere os campos (formato, algoritmo de Luhn e validade). Mapa vazio = tudo certo. A chave é o nome do campo da tela. */
	public Map<String, String> validar() {
		Map<String, String> erros = new LinkedHashMap<>();
		if (nome.length() < 3 || nome.length() > 60) {
			erros.put("cartaoNome", "Informe o nome como está impresso no cartão.");
		}
		if (numero.length() < 13 || numero.length() > 19 || !luhnValido(numero)) {
			erros.put("cartaoNumero", "Número de cartão inválido.");
		}
		if (!validadeOk()) {
			erros.put("cartaoValidade", "Validade inválida ou cartão vencido.");
		}
		if (cvv.length() < 3 || cvv.length() > 4) {
			erros.put("cartaoCvv", "Código de segurança inválido.");
		}
		return erros;
	}

	/** Bandeira pelo início do número (mesma regra de /js/cartao.js). Vazio quando não reconhece. */
	public String bandeira() {
		if (numero.matches("^4.*")) return "Visa";
		if (numero.matches("^(5[1-5]|2(2[2-9]|[3-6]|7[01]|720)).*")) return "Mastercard";
		if (numero.matches("^3[47].*")) return "Amex";
		if (numero.matches("^(606282|3841).*")) return "Hipercard";
		if (numero.matches("^(401178|401179|431274|438935|451416|457393|457631|457632|504175|506699|5067|509|627780|636297|636368|650|6516|6550).*")) return "Elo";
		if (numero.matches("^3(0[0-5]|[68]).*")) return "Diners";
		return "";
	}

	private boolean validadeOk() {
		if (mesValidade.length() != 2 || anoValidade.length() != 4) {
			return false;
		}
		int mes = Integer.parseInt(mesValidade);
		int ano = Integer.parseInt(anoValidade);
		if (mes < 1 || mes > 12) {
			return false;
		}
		return !YearMonth.of(ano, mes).isBefore(YearMonth.now(ZoneId.of("America/Sao_Paulo")));
	}

	static boolean luhnValido(String digitos) {
		int soma = 0;
		boolean dobrar = false;
		for (int i = digitos.length() - 1; i >= 0; i--) {
			int d = digitos.charAt(i) - '0';
			if (dobrar) {
				d *= 2;
				if (d > 9) {
					d -= 9;
				}
			}
			soma += d;
			dobrar = !dobrar;
		}
		return soma % 10 == 0;
	}

	private static String somenteDigitos(String texto) {
		return texto == null ? "" : texto.replaceAll("\\D", "");
	}

	/** Nunca imprime número, validade ou CVV (evita vazar em log). */
	@Override
	public String toString() {
		return "DadosCartao[final=" + (numero.length() >= 4 ? numero.substring(numero.length() - 4) : "****") + "]";
	}
}
