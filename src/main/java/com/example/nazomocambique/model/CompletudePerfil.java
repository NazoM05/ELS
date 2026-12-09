package com.example.nazomocambique.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Quanto do perfil do cliente está preenchido. Usado para incentivar o cadastro completo, que deixa o cliente
 * elegível para promoções e campanhas (aviso no "Meu perfil" e na home).
 *
 * @param percentual 0 a 100
 * @param pendentes  o que falta, na ordem da tela; cada item leva ao campo certo no /perfil
 */
public record CompletudePerfil(int percentual, List<Pendencia> pendentes) {

	/** Um dado que falta: o texto do item e o id do campo (âncora) na página do perfil. */
	public record Pendencia(String rotulo, String ancora) {}

	public static CompletudePerfil de(Usuario u, int quantidadeEnderecos) {
		List<Pendencia> faltam = new ArrayList<>();
		if (u == null) {
			return new CompletudePerfil(0, faltam);
		}
		if (vazio(u.getNome())) faltam.add(new Pendencia("Nome completo", "nome"));
		if (vazio(u.getTelefone())) faltam.add(new Pendencia("Telefone", "telefone"));
		if (vazio(u.getCpf())) faltam.add(new Pendencia("CPF", "cpf"));
		if (u.getDataNascimento() == null) faltam.add(new Pendencia("Data de nascimento", "dataNascimento"));
		if (quantidadeEnderecos <= 0) faltam.add(new Pendencia("Endereço de entrega", "enderecos"));
		int total = 5;
		int percentual = Math.round((total - faltam.size()) * 100f / total);
		return new CompletudePerfil(percentual, List.copyOf(faltam));
	}

	public boolean isCompleto() {
		return pendentes.isEmpty();
	}

	private static boolean vazio(String s) {
		return s == null || s.isBlank();
	}
}
