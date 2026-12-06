package com.example.nazomocambique.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

/**
 * Chave geral dos cupons (Configurações > Cupons e parcerias). Desligada: o checkout não mostra o campo de cupom,
 * nenhum cupom é aceito e o dashboard esconde as métricas. Mesmo esquema do FreteConfigService:
 * uploads/config/cupons.properties e valor atual em memória.
 */
@Service
@DependsOn("arquivosPersistentes")
public class CupomConfigService {

	private final Path arquivo;
	private volatile boolean ligado;

	public CupomConfigService() {
		this(Paths.get("uploads/config/cupons.properties"));
	}

	CupomConfigService(Path arquivo) {
		this.arquivo = arquivo;
	}

	@PostConstruct
	void carregar() {
		ligado = false;
		if (!Files.isRegularFile(arquivo)) return;
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
			p.load(r);
			ligado = Boolean.parseBoolean(p.getProperty("ligado", "false").trim());
		} catch (IOException e) {
			ligado = false;
		}
	}

	public boolean ligado() {
		return ligado;
	}

	public synchronized void definir(boolean novo) throws IOException {
		Properties p = new Properties();
		p.setProperty("ligado", String.valueOf(novo));
		Files.createDirectories(arquivo.getParent());
		try (Writer w = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8)) {
			p.store(w, "Cupons (gerado pela tela Configuracoes)");
		}
		ligado = novo;
	}
}
