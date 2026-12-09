package com.example.nazomocambique.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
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

import com.example.nazomocambique.model.Recursos;

import jakarta.annotation.PostConstruct;

/**
 * Guarda os recursos ligados/desligados da loja e as opções de acessibilidade. Mesmo esquema da AparenciaService:
 * arquivo uploads/config/recursos.properties (o H2 é em memória) e valor atual em memória.
 */
@Service
@DependsOn("arquivosPersistentes") // restaura uploads/ do banco antes de ler (Render)
public class RecursosService {

	private final Path arquivo;
	private volatile Recursos atual = Recursos.padrao();

	public RecursosService() {
		this(Paths.get("uploads/config/recursos.properties"));
	}

	RecursosService(Path arquivo) {
		this.arquivo = arquivo;
	}

	@PostConstruct
	void carregar() {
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
		Recursos padrao = Recursos.padrao();
		atual = new Recursos(
				bool(p, "noturno", padrao.noturno()), bool(p, "favoritos", padrao.favoritos()),
				bool(p, "carrossel", padrao.carrossel()), bool(p, "acessBotao", padrao.acessBotao()),
				modos(p.getProperty("daltonismo")), bool(p, "audio", padrao.audio()),
				bool(p, "contraste", padrao.contraste()), bool(p, "fonte", padrao.fonte()),
				bool(p, "animacoes", padrao.animacoes()), inteiro(p, "parcelas", padrao.parcelas()),
				decimal(p, "jurosMensal", padrao.jurosMensal()));
	}

	public Recursos obter() {
		return atual;
	}

	/** Salva tudo de uma vez. Modos de daltonismo desconhecidos são ignorados. */
	public synchronized void salvar(Recursos novos) throws IOException {
		Recursos limpo = new Recursos(novos.noturno(), novos.favoritos(), novos.carrossel(), novos.acessBotao(),
				filtrarModos(novos.daltonismo()), novos.audio(), novos.contraste(), novos.fonte(), novos.animacoes(),
				novos.parcelas(), novos.jurosMensal());
		Properties p = new Properties();
		p.setProperty("noturno", String.valueOf(limpo.noturno()));
		p.setProperty("favoritos", String.valueOf(limpo.favoritos()));
		p.setProperty("carrossel", String.valueOf(limpo.carrossel()));
		p.setProperty("acessBotao", String.valueOf(limpo.acessBotao()));
		p.setProperty("daltonismo", String.join(",", limpo.daltonismo().stream().sorted().toList()));
		p.setProperty("audio", String.valueOf(limpo.audio()));
		p.setProperty("contraste", String.valueOf(limpo.contraste()));
		p.setProperty("fonte", String.valueOf(limpo.fonte()));
		p.setProperty("animacoes", String.valueOf(limpo.animacoes()));
		p.setProperty("parcelas", String.valueOf(limpo.parcelas()));
		p.setProperty("jurosMensal", limpo.jurosMensal().toPlainString());
		Files.createDirectories(arquivo.getParent());
		try (Writer escritor = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8)) {
			p.store(escritor, "Recursos e acessibilidade (gerado pela tela Configuracoes)");
		}
		atual = limpo;
	}

	public synchronized void restaurarPadrao() throws IOException {
		Files.deleteIfExists(arquivo);
		atual = Recursos.padrao();
	}

	private static java.math.BigDecimal decimal(Properties p, String chave, java.math.BigDecimal padrao) {
		String v = p.getProperty(chave);
		if (v == null || v.isBlank()) return padrao;
		try {
			return new java.math.BigDecimal(v.trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			return padrao;
		}
	}

	private static boolean bool(Properties p, String chave, boolean padrao) {
		String v = p.getProperty(chave);
		return v == null ? padrao : Boolean.parseBoolean(v.trim());
	}

	private static int inteiro(Properties p, String chave, int padrao) {
		try {
			String v = p.getProperty(chave);
			return v == null ? padrao : Integer.parseInt(v.trim());
		} catch (NumberFormatException e) {
			return padrao;
		}
	}

	private static Set<String> modos(String csv) {
		if (csv == null) {
			return Set.copyOf(Recursos.MODOS);
		}
		Set<String> lista = new LinkedHashSet<>();
		for (String m : csv.split(",")) {
			lista.add(m.trim());
		}
		return filtrarModos(lista);
	}

	private static Set<String> filtrarModos(Collection<String> modos) {
		Set<String> ok = new LinkedHashSet<>();
		for (String m : modos) {
			if (m != null && Recursos.MODOS.contains(m)) {
				ok.add(m);
			}
		}
		return Set.copyOf(ok);
	}
}
