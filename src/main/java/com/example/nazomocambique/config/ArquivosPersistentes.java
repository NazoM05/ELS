package com.example.nazomocambique.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Guarda no banco de dados uma cópia de tudo o que a aplicação grava na pasta uploads/ (imagens de produto enviadas
 * pelo admin, logo, aparencia.properties, personalizacao.properties, pix.properties, black-friday.properties).
 *
 * <p>Por quê: no Render o disco do serviço é apagado a cada deploy, reinício ou hibernação do plano gratuito. Com o
 * banco PostgreSQL configurado (DB_URL), este componente:
 * <ol>
 *   <li>ao iniciar, recria em uploads/ os arquivos salvos no banco, ANTES dos serviços que leem essas configurações
 *       (eles têm {@code @DependsOn("arquivosPersistentes")});</li>
 *   <li>a cada poucos segundos, e ao desligar, copia para o banco o que foi criado, alterado ou apagado em uploads/.</li>
 * </ol>
 * Ligado por {@code app.arquivos.persistir-no-banco=true} (perfil render). No desenvolvimento local fica desligado:
 * a pasta uploads/ já fica no disco do computador. Se algo falhar aqui, a aplicação continua subindo normalmente.
 */
@Component("arquivosPersistentes")
public class ArquivosPersistentes {

	private static final Logger log = LoggerFactory.getLogger(ArquivosPersistentes.class);
	private static final Path RAIZ = Paths.get("uploads");
	private static final long TAMANHO_MAXIMO = 15L * 1024 * 1024;

	private final JdbcTemplate jdbc;
	private volatile boolean ativo;
	/** caminho relativo (com "/") -> data de modificação já copiada para o banco */
	private final Map<String, Long> copiados = new ConcurrentHashMap<>();

	public ArquivosPersistentes(DataSource dataSource,
			@Value("${app.arquivos.persistir-no-banco:false}") boolean ativo) {
		this.jdbc = new JdbcTemplate(dataSource);
		this.ativo = ativo;
	}

	@PostConstruct
	void restaurar() {
		if (!ativo) {
			return;
		}
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS arquivo_persistido ("
					+ "caminho VARCHAR(400) PRIMARY KEY, conteudo BYTEA NOT NULL, modificado_em BIGINT NOT NULL)");
			List<Map<String, Object>> salvos = jdbc.queryForList("SELECT caminho, modificado_em FROM arquivo_persistido");
			int restaurados = 0;
			for (Map<String, Object> linha : salvos) {
				String caminho = String.valueOf(linha.get("caminho"));
				long modificadoEm = ((Number) linha.get("modificado_em")).longValue();
				Path destino = resolver(caminho);
				if (destino == null) {
					continue;
				}
				byte[] conteudo = jdbc.queryForObject("SELECT conteudo FROM arquivo_persistido WHERE caminho = ?",
						(rs, i) -> rs.getBytes(1), caminho);
				if (conteudo == null) {
					continue;
				}
				Files.createDirectories(destino.getParent());
				Files.write(destino, conteudo);
				Files.setLastModifiedTime(destino, FileTime.fromMillis(modificadoEm));
				copiados.put(caminho, Files.getLastModifiedTime(destino).toMillis());
				restaurados++;
			}
			log.info("Arquivos de uploads/ restaurados do banco: {}", restaurados);
		} catch (Exception e) {
			ativo = false;
			log.warn("Cópia de uploads/ no banco desligada: não foi possível preparar ou ler a tabela arquivo_persistido ({}).",
					e.toString());
		}
	}

	/** Copia para o banco o que mudou em uploads/ desde a última vez. */
	@Scheduled(initialDelay = 10_000, fixedDelay = 10_000)
	public synchronized void sincronizar() {
		if (!ativo || !Files.isDirectory(RAIZ)) {
			return;
		}
		Set<String> vistos = new HashSet<>();
		try (Stream<Path> arquivos = Files.walk(RAIZ)) {
			for (Path arquivo : (Iterable<Path>) arquivos.filter(Files::isRegularFile)::iterator) {
				String caminho = RAIZ.relativize(arquivo).toString().replace('\\', '/');
				vistos.add(caminho);
				long modificadoEm = Files.getLastModifiedTime(arquivo).toMillis();
				Long anterior = copiados.get(caminho);
				if (anterior != null && anterior == modificadoEm) {
					continue;
				}
				if (Files.size(arquivo) > TAMANHO_MAXIMO) {
					log.warn("Arquivo grande demais para copiar no banco, ignorado: uploads/{}", caminho);
					copiados.put(caminho, modificadoEm);
					continue;
				}
				byte[] conteudo = Files.readAllBytes(arquivo);
				int alterados = jdbc.update("UPDATE arquivo_persistido SET conteudo = ?, modificado_em = ? WHERE caminho = ?",
						conteudo, modificadoEm, caminho);
				if (alterados == 0) {
					jdbc.update("INSERT INTO arquivo_persistido (caminho, conteudo, modificado_em) VALUES (?, ?, ?)",
							caminho, conteudo, modificadoEm);
				}
				copiados.put(caminho, modificadoEm);
			}
			for (String caminho : Set.copyOf(copiados.keySet())) {
				if (!vistos.contains(caminho)) {
					jdbc.update("DELETE FROM arquivo_persistido WHERE caminho = ?", caminho);
					copiados.remove(caminho);
				}
			}
		} catch (IOException | RuntimeException e) {
			log.warn("Falha ao copiar uploads/ para o banco; tenta de novo em instantes ({}).", e.toString());
		}
	}

	@PreDestroy
	void aoDesligar() {
		sincronizar();
	}

	/** Caminho dentro de uploads/; null se o nome tentar sair da pasta. */
	private static Path resolver(String caminho) {
		Path raiz = RAIZ.toAbsolutePath().normalize();
		Path destino = raiz.resolve(caminho).normalize();
		return destino.startsWith(raiz) && !destino.equals(raiz) ? destino : null;
	}
}
