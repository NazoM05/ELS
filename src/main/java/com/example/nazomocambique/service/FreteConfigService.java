package com.example.nazomocambique.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;

import com.example.nazomocambique.model.FreteConfig;

import jakarta.annotation.PostConstruct;

/**
 * Guarda as escolhas de frete da tela Configurações. Mesmo esquema do RecursosService: arquivo
 * uploads/config/frete.properties (o H2 é em memória) e valor atual em memória. O token do Melhor Envio NÃO passa por aqui.
 */
@Service
@DependsOn("arquivosPersistentes") // restaura uploads/ do banco antes de ler (Render)
public class FreteConfigService {

	static final BigDecimal MAX_ACRESCIMO = new BigDecimal("200");
	static final int MAX_DIAS_EXTRAS = 30;
	static final int MAX_ENDERECO_RETIRADA = 150;

	private final Path arquivo;
	private volatile FreteConfig atual = FreteConfig.padrao();

	public FreteConfigService() {
		this(Paths.get("uploads/config/frete.properties"));
	}

	FreteConfigService(Path arquivo) {
		this.arquivo = arquivo;
	}

	@PostConstruct
	void carregar() {
		regras = com.example.nazomocambique.model.RegrasFrete.PADRAO;
		PedidoService.usarRegras(regras);
		if (!Files.isRegularFile(arquivo)) {
			return;
		}
		Properties p = new Properties();
		try (Reader leitor = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
			p.load(leitor);
		} catch (IOException e) {
			e.printStackTrace();
			return; // arquivo ilegível: segue com o padrão
		}
		FreteConfig padrao = FreteConfig.padrao();
		try {
			atual = new FreteConfig(Boolean.parseBoolean(p.getProperty("melhorEnvio", "false").trim()),
					p.getProperty("ambiente"), p.getProperty("cepOrigem"), ids(p.getProperty("transportadoras"), padrao),
					new BigDecimal(p.getProperty("acrescimo", "0").trim()),
					Integer.parseInt(p.getProperty("diasExtras", "0").trim()),
					Boolean.parseBoolean(p.getProperty("retirada", "false").trim()), p.getProperty("enderecoRetirada"),
					p.getProperty("plano"), Boolean.parseBoolean(p.getProperty("uberFlash", "false").trim()));
		} catch (NumberFormatException e) {
			atual = padrao;
		}
		try {
			regras = new com.example.nazomocambique.model.RegrasFrete(numero(p, "gratisSul"), numero(p, "gratisDemais"),
					numero(p, "valorPadrao"));
		} catch (NumberFormatException e) {
			regras = com.example.nazomocambique.model.RegrasFrete.PADRAO;
		}
		PedidoService.usarRegras(regras);
	}

	private static BigDecimal numero(Properties p, String chave) {
		String v = p.getProperty(chave);
		return v == null || v.isBlank() ? null : new BigDecimal(v.trim());
	}

	public FreteConfig obter() {
		return atual;
	}

	private volatile com.example.nazomocambique.model.RegrasFrete regras = com.example.nazomocambique.model.RegrasFrete.PADRAO;

	public com.example.nazomocambique.model.RegrasFrete regras() {
		return regras;
	}

	static final BigDecimal MAX_MINIMO_GRATIS = new BigDecimal("10000.00");
	static final BigDecimal MAX_FRETE_PADRAO = new BigDecimal("500.00");

	/** Salva junto as regras de frete grátis/frete fixo. @throws IllegalArgumentException com a mensagem para o administrador */
	public synchronized void salvar(FreteConfig novo, com.example.nazomocambique.model.RegrasFrete novasRegras) throws IOException {
		com.example.nazomocambique.model.RegrasFrete r = novasRegras == null ? regras : novasRegras;
		if (r.gratisSul().compareTo(MAX_MINIMO_GRATIS) > 0 || r.gratisDemais().compareTo(MAX_MINIMO_GRATIS) > 0) {
			throw new IllegalArgumentException("O mínimo para frete grátis pode ser de no máximo R$ 10.000,00.");
		}
		if (r.valorPadrao().compareTo(MAX_FRETE_PADRAO) > 0) {
			throw new IllegalArgumentException("O frete fixo pode ser de no máximo R$ 500,00.");
		}
		com.example.nazomocambique.model.RegrasFrete anterior = regras;
		regras = r;
		try {
			salvar(novo);
		} catch (IOException | RuntimeException e) {
			regras = anterior;
			throw e;
		}
	}

	/** Valida e salva tudo de uma vez. @throws IllegalArgumentException com a mensagem para o administrador */
	public synchronized void salvar(FreteConfig novo) throws IOException {
		if (!novo.cepOrigem().isEmpty() && novo.cepOrigem().length() != 8) {
			throw new IllegalArgumentException("O CEP de origem precisa ter 8 números.");
		}
		if (novo.acrescimo().compareTo(MAX_ACRESCIMO) > 0) {
			throw new IllegalArgumentException("O acréscimo por envio pode ser de no máximo R$ 200,00.");
		}
		if (novo.diasExtras() > MAX_DIAS_EXTRAS) {
			throw new IllegalArgumentException("Os dias extras podem ser no máximo " + MAX_DIAS_EXTRAS + ".");
		}
		if ("basico".equals(novo.plano()) && novo.enderecoRetirada().isEmpty()) {
			throw new IllegalArgumentException("No plano Básico a loja só tem retirada: informe o endereço de retirada.");
		}
		if (novo.retirada() && novo.enderecoRetirada().isEmpty()) {
			throw new IllegalArgumentException("Informe o endereço onde o cliente retira o pedido.");
		}
		if (novo.enderecoRetirada().length() > MAX_ENDERECO_RETIRADA) {
			throw new IllegalArgumentException("O endereço de retirada pode ter no máximo " + MAX_ENDERECO_RETIRADA + " caracteres.");
		}
		FreteConfig limpo = new FreteConfig(novo.melhorEnvio(), novo.ambiente(), novo.cepOrigem(),
				filtrar(novo.transportadoras()), novo.acrescimo().setScale(2, java.math.RoundingMode.HALF_UP),
				novo.diasExtras(), novo.retirada(), novo.enderecoRetirada(), novo.plano(), novo.uberFlash());
		Properties p = new Properties();
		p.setProperty("melhorEnvio", String.valueOf(limpo.melhorEnvio()));
		p.setProperty("ambiente", limpo.ambiente());
		p.setProperty("cepOrigem", limpo.cepOrigem());
		p.setProperty("transportadoras", String.join(",", limpo.transportadoras().stream().sorted().toList()));
		p.setProperty("acrescimo", limpo.acrescimo().toPlainString());
		p.setProperty("diasExtras", String.valueOf(limpo.diasExtras()));
		p.setProperty("retirada", String.valueOf(limpo.retirada()));
		p.setProperty("enderecoRetirada", limpo.enderecoRetirada());
		p.setProperty("plano", limpo.plano());
		p.setProperty("uberFlash", String.valueOf(limpo.uberFlash()));
		p.setProperty("gratisSul", regras.gratisSul().toPlainString());
		p.setProperty("gratisDemais", regras.gratisDemais().toPlainString());
		p.setProperty("valorPadrao", regras.valorPadrao().toPlainString());
		Files.createDirectories(arquivo.getParent());
		try (Writer escritor = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8)) {
			p.store(escritor, "Frete e entrega (gerado pela tela Configuracoes)");
		}
		atual = limpo;
		PedidoService.usarRegras(regras);
	}

	public synchronized void restaurarPadrao() throws IOException {
		Files.deleteIfExists(arquivo);
		atual = FreteConfig.padrao();
		regras = com.example.nazomocambique.model.RegrasFrete.PADRAO;
		PedidoService.usarRegras(regras);
	}

	private static Set<String> ids(String csv, FreteConfig padrao) {
		if (csv == null) {
			return padrao.transportadoras();
		}
		Set<String> lista = new LinkedHashSet<>();
		for (String id : csv.split(",")) {
			lista.add(id.trim());
		}
		return filtrar(lista);
	}

	private static Set<String> filtrar(Collection<String> ids) {
		Set<String> ok = new LinkedHashSet<>();
		for (String id : ids) {
			if (FreteConfig.TRANSPORTADORAS.stream().anyMatch(t -> t.id().equals(id))) {
				ok.add(id);
			}
		}
		return Set.copyOf(ok);
	}
}
