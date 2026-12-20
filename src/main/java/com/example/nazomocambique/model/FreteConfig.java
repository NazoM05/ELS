package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Escolhas da loja para o frete (tela Configurações > Frete e entrega).
 *
 * @param melhorEnvio     true: cota as transportadoras pelo Melhor Envio
 * @param ambiente        "sandbox" (testes, não cobra nada) ou "producao"
 * @param cepOrigem       CEP de onde a loja despacha (8 dígitos); obrigatório para cotar no Melhor Envio
 * @param transportadoras ids das transportadoras ligadas (ver {@link #TRANSPORTADORAS})
 * @param acrescimo       valor em R$ somado a cada opção (embalagem, taxa de manuseio)
 * @param diasExtras      dias somados ao prazo de cada opção (tempo para separar e embalar)
 * @param retirada        true: o checkout oferece "Retirar na loja", sem frete
 * @param enderecoRetirada onde o cliente busca o pedido (aparece no checkout)
 * @param plano           "vitrine", "basico", "intermediario", "completo" ou vazio (vazio: vale LOJA_PLANO)
 * @param uberFlash       true: o checkout oferece "Uber Flash (a combinar)", valor acertado depois com o cliente
 */
public record FreteConfig(boolean melhorEnvio, String ambiente, String cepOrigem, Set<String> transportadoras,
		BigDecimal acrescimo, int diasExtras, boolean retirada, String enderecoRetirada, String plano, boolean uberFlash) {

	public FreteConfig(boolean melhorEnvio, String ambiente, String cepOrigem, Set<String> transportadoras,
			BigDecimal acrescimo, int diasExtras, boolean retirada, String enderecoRetirada, String plano) {
		this(melhorEnvio, ambiente, cepOrigem, transportadoras, acrescimo, diasExtras, retirada, enderecoRetirada, plano, false);
	}

	public FreteConfig(boolean melhorEnvio, String ambiente, String cepOrigem, Set<String> transportadoras,
			BigDecimal acrescimo, int diasExtras, boolean retirada, String enderecoRetirada) {
		this(melhorEnvio, ambiente, cepOrigem, transportadoras, acrescimo, diasExtras, retirada, enderecoRetirada, "");
	}

	public FreteConfig(boolean melhorEnvio, String ambiente, String cepOrigem, Set<String> transportadoras,
			BigDecimal acrescimo, int diasExtras) {
		this(melhorEnvio, ambiente, cepOrigem, transportadoras, acrescimo, diasExtras, false, "");
	}

	public record Transportadora(String id, String nome) {
	}

	/** O "id" é um pedaço do nome que o Melhor Envio devolve (ex.: "Azul Cargo Express" contém "azul"). */
	public static final List<Transportadora> TRANSPORTADORAS = List.of(
			new Transportadora("correios", "Correios"), new Transportadora("jadlog", "Jadlog"),
			new Transportadora("azul", "Azul Cargo Express"), new Transportadora("loggi", "Loggi"),
			new Transportadora("latam", "LATAM Cargo"), new Transportadora("buslog", "Buslog"));

	public static final String SANDBOX = "sandbox";
	public static final String PRODUCAO = "producao";

	public FreteConfig {
		ambiente = PRODUCAO.equals(ambiente) ? PRODUCAO : SANDBOX;
		cepOrigem = cepOrigem == null ? "" : cepOrigem.replaceAll("\\D", "");
		transportadoras = transportadoras == null ? Set.of() : Set.copyOf(transportadoras);
		acrescimo = acrescimo == null || acrescimo.signum() < 0 ? BigDecimal.ZERO.setScale(2) : acrescimo;
		diasExtras = Math.max(0, diasExtras);
		enderecoRetirada = enderecoRetirada == null ? "" : enderecoRetirada.strip();
		plano = plano == null || plano.isBlank() ? "" : PlanoLoja.de(plano).name().toLowerCase(Locale.ROOT);
	}

	/** Tudo desligado: a loja usa a entrega padrão (frete fixo por região). */
	public static FreteConfig padrao() {
		return new FreteConfig(false, SANDBOX, "", Set.copyOf(TRANSPORTADORAS.stream().map(Transportadora::id).toList()),
				BigDecimal.ZERO.setScale(2), 0);
	}

	/** Id da transportadora a partir do nome vindo da API; vazio quando não é nenhuma das conhecidas. */
	public static String idDaEmpresa(String empresa) {
		if (empresa == null) {
			return "";
		}
		String nome = Normalizer.normalize(empresa, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
		return TRANSPORTADORAS.stream().map(Transportadora::id).filter(nome::contains).findFirst().orElse("");
	}

	public boolean ativa(String empresa) {
		String id = idDaEmpresa(empresa);
		return !id.isEmpty() && transportadoras.contains(id);
	}
}
