package com.example.nazomocambique.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.nazomocambique.model.Campanha;

import jakarta.annotation.PostConstruct;

/**
 * Campanhas da loja (banner do carrossel + página de coleção), criadas na tela Configurações > Campanhas.
 * Guardadas em uploads/config/campanhas.properties e uploads/campanhas (imagens), como a aparência: o H2 é em memória.
 * Sem arquivo salvo, valem as três campanhas originais da loja.
 */
@Service
@DependsOn("arquivosPersistentes") // restaura uploads/ do banco antes de ler (Render)
public class CampanhaService {

	/** Servida em /campanha-img/** pelo ImagensWebConfig. */
	public static final Path PASTA_IMAGENS = Paths.get("uploads/campanhas");
	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private static final Path ARQUIVO_CONFIG = Paths.get("uploads/config/campanhas.properties");
	private static final long TAMANHO_MAXIMO = 2L * 1024 * 1024; // 2 MB
	private static final int MAX_PRODUTOS = 60;
	private static final Pattern COR_HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");
	private static final Pattern ID = Pattern.compile("^[0-9a-f]{8}$");
	private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
	private static final Pattern IMAGEM_ENVIADA = Pattern.compile("^[0-9a-f\\-]{36}\\.(png|jpg|webp|gif)$");
	private static final Pattern IMAGEM_ESTATICA = Pattern.compile("^static:[a-z0-9._-]+(\\?v=[0-9]+)?$");
	/** Endereços das coleções que já existem no sistema: nenhuma campanha nova pode usá-los. */
	private static final Set<String> RESERVADOS = Set.of("vice-city", "tricolor", "urban-culture");

	private final Path arquivoConfig;
	private final Path pastaImagens;
	private volatile List<Campanha> atual;

	public CampanhaService() {
		this(ARQUIVO_CONFIG, PASTA_IMAGENS);
	}

	CampanhaService(Path arquivoConfig, Path pastaImagens) {
		this.arquivoConfig = arquivoConfig;
		this.pastaImagens = pastaImagens;
		this.atual = originais();
	}

	/** Frase da Urban Culture: a coleção são camisetas e moletons oversized de algodão. */
	static final String TEXTO_URBAN_CULTURE = "Camisetas e moletons oversized para quem faz da rua o seu palco.";
	/** Frase antiga (falava de grafite e skate park, que a coleção não tem); trocada ao carregar se ninguém a editou. */
	static final String TEXTO_URBAN_CULTURE_ANTIGO = "Moletons e peças com grafite, pixação e atitude de skate park.";

	/**
	 * Banner do Tricolor: responde preço/parcelas e frete antes do clique, e o botão diz o que a pessoa ganha.
	 * {parcelas} e {freteSul} são trocados pelos valores das Configurações ao mostrar o carrossel.
	 */
	static final String TEXTO_TRICOLOR = "Camisa oficial em até {parcelas}x sem juros. Frete grátis no Sul acima de {freteSul}.";
	static final String BOTAO_TRICOLOR = "QUERO O MEU MANTO";
	/** Textos antigos do banner do Tricolor; trocados ao carregar se ninguém os editou. */
	static final String TEXTO_TRICOLOR_ANTIGO = "Vista as cores da nossa história com a nova camisa oficial.";
	static final String BOTAO_ANTIGO = "VER COLEÇÃO";

	/** As três campanhas que já estavam no carrossel. */
	static List<Campanha> originais() {
		return List.of(
				new Campanha("a0000001", "tricolor", "Imortal Tricolor", "NOVO MANTO", "DO TRICOLOR.",
						"CHEGOU · NOVA TEMPORADA", TEXTO_TRICOLOR, BOTAO_TRICOLOR,
						"#7CC4F2", "static:banner-tricolor-manto.jpg?v=2",
						"Torcedores comemorando com camisas listradas azul, preta e branca do manto tricolor", "",
						null, null, true, true, true),
				new Campanha("a0000002", "vice-city", "Coleção Vice City", "SINTA-SE NOS 80'S.", "VICE CITY.",
						"VICE CITY · NOVA COLEÇÃO", "Neon, praia e atitude. Conheça as peças da nova coleção.", "VER COLEÇÃO",
						"#5FD6CF", "static:banner-vice-city-80s.jpg?v=4",
						"Quatro amigos passeando ao pôr do sol em uma avenida de praia nos anos 80, com camisa havaiana, corta-vento colorido e camiseta 86 Ocean Dr.",
						"", null, null, true, true, true),
				new Campanha("a0000003", "urban-culture", "Nazo · Urban Culture", "A RUA É", "O SEU PALCO.",
						"NAZO · URBAN CULTURE", TEXTO_URBAN_CULTURE, "VER COLEÇÃO",
						"#FFB84D", "static:banner-urban-culture.jpg?v=2",
						"Dois jovens em um skate park cheio de grafites: ele de moletom preto com rosas azuis na manga e ela de costas com moletom off-white estampado de rosas",
						"", null, null, true, true, true));
	}

	@PostConstruct
	void carregar() {
		if (!Files.isRegularFile(arquivoConfig)) {
			return;
		}
		Properties p = new Properties();
		try (Reader leitor = Files.newBufferedReader(arquivoConfig, StandardCharsets.UTF_8)) {
			p.load(leitor);
		} catch (IOException e) {
			e.printStackTrace();
			return; // arquivo ilegível: segue com as originais
		}
		List<Campanha> lista = new ArrayList<>();
		String ids = p.getProperty("ids", "");
		for (String id : ids.split(",")) {
			Campanha c = ler(p, id.trim());
			if (c != null) {
				if (c.fixa() && "tricolor".equals(c.slug()) && TEXTO_TRICOLOR_ANTIGO.equals(c.texto())) {
					c = new Campanha(c.id(), c.slug(), c.nome(), c.titulo1(), c.titulo2(), c.selo(), TEXTO_TRICOLOR,
							BOTAO_ANTIGO.equals(c.botao()) ? BOTAO_TRICOLOR : c.botao(), c.acento(), c.imagem(), c.alt(),
							c.produtos(), c.inicio(), c.fim(), c.ativa(), c.noCarrossel(), c.fixa());
				}
				if (c.fixa() && TEXTO_URBAN_CULTURE_ANTIGO.equals(c.texto())) {
					c = new Campanha(c.id(), c.slug(), c.nome(), c.titulo1(), c.titulo2(), c.selo(), TEXTO_URBAN_CULTURE,
							c.botao(), c.acento(), c.imagem(), c.alt(), c.produtos(), c.inicio(), c.fim(), c.ativa(),
							c.noCarrossel(), c.fixa());
				}
				lista.add(c);
			}
		}
		atual = Collections.unmodifiableList(lista);
	}

	private Campanha ler(Properties p, String id) {
		if (!ID.matcher(id).matches()) {
			return null;
		}
		String k = "c." + id + ".";
		String slug = p.getProperty(k + "slug", "");
		String nome = p.getProperty(k + "nome", "").trim();
		String acento = p.getProperty(k + "acento", "");
		String imagem = p.getProperty(k + "imagem", "");
		if (nome.isEmpty() || !SLUG.matcher(slug).matches() || !COR_HEX.matcher(acento).matches()) {
			return null;
		}
		boolean estatica = IMAGEM_ESTATICA.matcher(imagem).matches();
		boolean enviada = IMAGEM_ENVIADA.matcher(imagem).matches() && Files.isRegularFile(pastaImagens.resolve(imagem));
		if (!estatica && !enviada) {
			return null; // imagem sumiu: não mostra um banner quebrado
		}
		return new Campanha(id, slug, nome, p.getProperty(k + "t1", ""), p.getProperty(k + "t2", ""),
				p.getProperty(k + "selo", ""), p.getProperty(k + "texto", ""), p.getProperty(k + "botao", "VER COLEÇÃO"),
				acento.toUpperCase(Locale.ROOT), imagem, p.getProperty(k + "alt", nome), p.getProperty(k + "produtos", ""),
				data(p.getProperty(k + "inicio")), data(p.getProperty(k + "fim")),
				Boolean.parseBoolean(p.getProperty(k + "ativa", "true")),
				Boolean.parseBoolean(p.getProperty(k + "carrossel", "true")),
				Boolean.parseBoolean(p.getProperty(k + "fixa", "false")));
	}

	// ---------- consultas ----------

	public static LocalDate hoje() {
		return LocalDate.now(FUSO);
	}

	public List<Campanha> todas() {
		return atual;
	}

	public Optional<Campanha> porId(String id) {
		return atual.stream().filter(c -> c.id().equals(id)).findFirst();
	}

	/** Campanha nova (não fixa) no ar com esse endereço, para a página /colecao/{slug}. */
	public Optional<Campanha> paginaNoAr(String slug) {
		LocalDate hoje = hoje();
		return atual.stream().filter(c -> !c.fixa() && c.slug().equals(slug) && c.noAr(hoje)).findFirst();
	}

	/** Campanha fixa (Vice City, Tricolor, Urban Culture) pelo endereço: dá a faixa e o texto da página da coleção. */
	public Optional<Campanha> fixaPorSlug(String slug) {
		return atual.stream().filter(c -> c.fixa() && c.slug().equals(slug)).findFirst();
	}

	/** Banners do carrossel da home: no ar e marcados para aparecer ali. */
	public List<Campanha> noCarrossel() {
		LocalDate hoje = hoje();
		return atual.stream().filter(c -> c.noCarrossel() && c.noAr(hoje)).toList();
	}

	/** CSS da cor de destaque de cada campanha (só hex validado e id hexadecimal: seguro para imprimir sem escape). */
	public String cssAcentos() {
		StringBuilder css = new StringBuilder();
		for (Campanha c : atual) {
			css.append('.').append(c.classeAcento()).append("{--pm-acento:").append(c.acento()).append(";}");
		}
		return css.toString();
	}

	// ---------- alterações ----------

	/**
	 * Cria (id nulo) ou atualiza uma campanha. Sem arquivo na edição, a imagem atual é mantida.
	 * Nas campanhas fixas o endereço e os produtos não mudam (as páginas delas já existem).
	 * @throws IllegalArgumentException com mensagem pronta para mostrar ao admin
	 */
	public synchronized Campanha salvar(String id, String nome, String texto, String botao, String acento, String slug,
			String inicio, String fim, String produtos, boolean ativa, boolean noCarrossel, MultipartFile imagem)
			throws IOException {
		Campanha existente = null;
		if (id != null && !id.isBlank()) {
			existente = porId(id).orElseThrow(() -> new IllegalArgumentException("Campanha não encontrada."));
		}
		String nomeLimpo = nome == null ? "" : nome.trim();
		if (nomeLimpo.length() < 2 || nomeLimpo.length() > 40) {
			throw new IllegalArgumentException("O nome da campanha deve ter de 2 a 40 letras.");
		}
		String textoLimpo = texto == null ? "" : texto.trim();
		if (textoLimpo.length() > 70) {
			throw new IllegalArgumentException("A frase do banner deve ter no máximo 70 letras.");
		}
		String botaoLimpo = botao == null || botao.isBlank() ? "Ver coleção" : botao.trim();
		if (botaoLimpo.length() > 20) {
			throw new IllegalArgumentException("O texto do botão deve ter no máximo 20 letras.");
		}
		if (acento == null || !COR_HEX.matcher(acento.trim()).matches()) {
			throw new IllegalArgumentException("Cor de destaque inválida. Use o formato #RRGGBB.");
		}
		LocalDate dataInicio = data(inicio, "início");
		LocalDate dataFim = data(fim, "fim");
		if (dataInicio != null && dataFim != null && dataFim.isBefore(dataInicio)) {
			throw new IllegalArgumentException("A data de fim não pode ser antes da data de início.");
		}

		boolean fixa = existente != null && existente.fixa();
		String slugFinal;
		String produtosFinal;
		if (fixa) {
			slugFinal = existente.slug();
			produtosFinal = existente.produtos();
		} else {
			slugFinal = slug == null || slug.isBlank() ? slugify(nomeLimpo) : slug.trim().toLowerCase(Locale.ROOT);
			validarSlug(slugFinal, existente == null ? null : existente.id());
			produtosFinal = produtosValidos(produtos);
		}

		boolean trocouImagem = imagem != null && !imagem.isEmpty();
		if (existente == null && !trocouImagem) {
			throw new IllegalArgumentException("Escolha a imagem do banner (1800 × 600 px).");
		}
		String imagemFinal = existente == null ? null : existente.imagem();
		if (trocouImagem) {
			imagemFinal = ImagemUpload.gravar(imagem, pastaImagens, TAMANHO_MAXIMO, "imagem do banner");
		}

		String idFinal = existente == null ? novoId() : existente.id();
		String t1;
		String t2;
		if (fixa && nomeLimpo.equals(existente.nome())) {
			t1 = existente.titulo1();
			t2 = existente.titulo2();
		} else {
			String[] partes = dividirTitulo(nomeLimpo);
			t1 = partes[0];
			t2 = partes[1];
		}
		String selo = existente != null && nomeLimpo.equals(existente.nome()) ? existente.selo() : "NOVA COLEÇÃO";
		String alt = existente != null && !trocouImagem && nomeLimpo.equals(existente.nome()) ? existente.alt()
				: "Banner da campanha " + nomeLimpo;
		Campanha nova = new Campanha(idFinal, slugFinal, nomeLimpo, t1, t2, selo, textoLimpo, botaoLimpo.toUpperCase(Locale.ROOT),
				acento.trim().toUpperCase(Locale.ROOT), imagemFinal, alt, produtosFinal, dataInicio, dataFim, ativa,
				noCarrossel, fixa);

		List<Campanha> lista = new ArrayList<>(atual);
		if (existente == null) {
			lista.add(0, nova);
		} else {
			lista.set(lista.indexOf(existente), nova);
		}
		try {
			persistir(lista);
		} catch (IOException | RuntimeException e) {
			if (trocouImagem) {
				apagarImagem(imagemFinal); // não deixa arquivo órfão se a configuração não foi gravada
			}
			throw e;
		}
		atual = Collections.unmodifiableList(lista);
		if (trocouImagem && existente != null) {
			apagarImagem(existente.imagem());
		}
		return nova;
	}

	/** Liga ou desliga a campanha sem apagar (rascunho). */
	public synchronized void definirAtiva(String id, boolean ativa) throws IOException {
		Campanha c = porId(id).orElseThrow(() -> new IllegalArgumentException("Campanha não encontrada."));
		List<Campanha> lista = new ArrayList<>(atual);
		lista.set(lista.indexOf(c), new Campanha(c.id(), c.slug(), c.nome(), c.titulo1(), c.titulo2(), c.selo(), c.texto(),
				c.botao(), c.acento(), c.imagem(), c.alt(), c.produtos(), c.inicio(), c.fim(), ativa, c.noCarrossel(), c.fixa()));
		persistir(lista);
		atual = Collections.unmodifiableList(lista);
	}

	public synchronized void excluir(String id) throws IOException {
		Campanha c = porId(id).orElseThrow(() -> new IllegalArgumentException("Campanha não encontrada."));
		List<Campanha> lista = new ArrayList<>(atual);
		lista.remove(c);
		persistir(lista);
		atual = Collections.unmodifiableList(lista);
		apagarImagem(c.imagem());
	}

	/** Volta às três campanhas originais e apaga as imagens enviadas. */
	public synchronized void restaurarOriginais() throws IOException {
		List<Campanha> antigas = atual;
		Files.deleteIfExists(arquivoConfig);
		atual = originais();
		for (Campanha c : antigas) {
			apagarImagem(c.imagem());
		}
	}

	// ---------- apoio ----------

	private void persistir(List<Campanha> lista) throws IOException {
		Properties p = new Properties();
		StringBuilder ids = new StringBuilder();
		for (Campanha c : lista) {
			if (ids.length() > 0) {
				ids.append(',');
			}
			ids.append(c.id());
			String k = "c." + c.id() + ".";
			p.setProperty(k + "slug", c.slug());
			p.setProperty(k + "nome", c.nome());
			p.setProperty(k + "t1", c.titulo1());
			p.setProperty(k + "t2", c.titulo2());
			p.setProperty(k + "selo", c.selo());
			p.setProperty(k + "texto", c.texto());
			p.setProperty(k + "botao", c.botao());
			p.setProperty(k + "acento", c.acento());
			p.setProperty(k + "imagem", c.imagem());
			p.setProperty(k + "alt", c.alt());
			p.setProperty(k + "produtos", c.produtos() == null ? "" : c.produtos());
			p.setProperty(k + "inicio", c.dataInicio());
			p.setProperty(k + "fim", c.dataFim());
			p.setProperty(k + "ativa", String.valueOf(c.ativa()));
			p.setProperty(k + "carrossel", String.valueOf(c.noCarrossel()));
			p.setProperty(k + "fixa", String.valueOf(c.fixa()));
		}
		p.setProperty("ids", ids.toString());
		Files.createDirectories(arquivoConfig.getParent());
		try (Writer escritor = Files.newBufferedWriter(arquivoConfig, StandardCharsets.UTF_8)) {
			p.store(escritor, "Campanhas da loja (gerado pela tela Configuracoes)");
		}
	}

	private void validarSlug(String slug, String idAtual) {
		if (slug.length() > 40 || !SLUG.matcher(slug).matches()) {
			throw new IllegalArgumentException("O endereço da página deve ter só letras minúsculas, números e hífen (ex.: verao-neon).");
		}
		boolean emUso = RESERVADOS.contains(slug)
				|| atual.stream().anyMatch(c -> c.slug().equals(slug) && !c.id().equals(idAtual));
		if (emUso) {
			throw new IllegalArgumentException("Já existe uma campanha com o endereço /colecao/" + slug + ". Escolha outro.");
		}
	}

	private String produtosValidos(String csv) {
		Set<Long> ids = new LinkedHashSet<>();
		if (csv != null && !csv.isBlank()) {
			for (String parte : csv.split(",")) {
				try {
					long v = Long.parseLong(parte.trim());
					if (v > 0) {
						ids.add(v);
					}
				} catch (NumberFormatException e) {
					// ignora
				}
			}
		}
		if (ids.size() > MAX_PRODUTOS) {
			throw new IllegalArgumentException("Escolha no máximo " + MAX_PRODUTOS + " produtos por coleção.");
		}
		StringBuilder sb = new StringBuilder();
		for (Long v : ids) {
			if (sb.length() > 0) {
				sb.append(',');
			}
			sb.append(v);
		}
		return sb.toString();
	}

	/** "Verão Neon" vira "VERÃO" + "NEON." (a última palavra ganha a cor de destaque). */
	static String[] dividirTitulo(String nome) {
		String maiusculo = nome.toUpperCase(Locale.ROOT);
		int corte = maiusculo.lastIndexOf(' ');
		if (corte < 0) {
			return new String[] { "", maiusculo + "." };
		}
		return new String[] { maiusculo.substring(0, corte), maiusculo.substring(corte + 1) + "." };
	}

	static String slugify(String texto) {
		String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return semAcento.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
	}

	private String novoId() {
		String id;
		do {
			id = UUID.randomUUID().toString().substring(0, 8);
		} while (porId(id).isPresent());
		return id;
	}

	private static LocalDate data(String texto) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		try {
			return LocalDate.parse(texto.trim());
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	private static LocalDate data(String texto, String rotulo) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		try {
			return LocalDate.parse(texto.trim());
		} catch (DateTimeParseException e) {
			throw new IllegalArgumentException("Data de " + rotulo + " inválida.");
		}
	}

	private void apagarImagem(String nome) {
		if (nome == null || !IMAGEM_ENVIADA.matcher(nome).matches()) {
			return; // só apaga arquivos com o nome que o próprio sistema gera (nunca as imagens do projeto)
		}
		try {
			Files.deleteIfExists(pastaImagens.resolve(nome));
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
