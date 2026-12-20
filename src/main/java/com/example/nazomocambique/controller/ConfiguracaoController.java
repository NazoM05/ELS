package com.example.nazomocambique.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.CatalogoPersonalizacao;
import com.example.nazomocambique.model.CatalogoPersonalizacao.Campo;
import com.example.nazomocambique.model.CatalogoPersonalizacao.Grupo;
import com.example.nazomocambique.model.CatalogoPersonalizacao.GrupoCores;
import com.example.nazomocambique.model.CatalogoPersonalizacao.ItemCor;
import com.example.nazomocambique.model.CatalogoPersonalizacao.Pagina;
import com.example.nazomocambique.model.CatalogoPersonalizacao.Secao;
import com.example.nazomocambique.model.Campanha;
import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.model.Pacote;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.Recursos;
import com.example.nazomocambique.service.AparenciaService;
import com.example.nazomocambique.service.CampanhaService;
import com.example.nazomocambique.service.CotacaoMelhorEnvio;
import com.example.nazomocambique.service.FreteConfigService;
import com.example.nazomocambique.service.MelhorEnvioIndisponivelException;
import com.example.nazomocambique.service.ProdutoService;
import com.example.nazomocambique.service.RecursosService;
import com.example.nazomocambique.service.PersonalizacaoService;

/**
 * Tela "Configurações" do painel: cor principal e logo, e a personalização de textos e cores do site todo
 * e de cada página. Acesso só para ADMIN (ver SecurityConfig).
 */
@Controller
@RequestMapping("/admin/configuracoes")
public class ConfiguracaoController {

	// Marcadores da prévia ao vivo: a tela troca pela cor escolhida (e o contraste/filtro calculados no navegador)
	private static final String MARCA_COR = "__COR__";
	private static final String MARCA_CONTRASTE = "__CONTRASTE__";
	private static final String MARCA_FILTRO = "__FILTRO__";

	/** Campo de texto como a tela precisa: valor em uso + padrão para o botão "voltar ao padrão". */
	public record CampoTela(String chave, String rotulo, String padrao, String valor, boolean longo, boolean opcional,
			int limite, boolean alterado) {
	}

	public record GrupoTela(String nome, List<CampoTela> campos) {
	}

	/** Cor como a tela precisa: valor salvo (vazio = padrão) e a regra de CSS para a prévia. */
	public record CorTela(String chave, String rotulo, String valor, String regra) {
	}

	public record GrupoCorTela(String nome, List<CorTela> itens, int alterados) {
	}

	/** Item do menu da esquerda: id da seção que ele abre, se é a atual e quantos itens estão fora do padrão. */
	public record ItemMenu(String id, String nome, boolean atual, int alterados) {
	}

	/** Página listada no índice "Editar uma página específica". */
	public record PaginaItem(String secaoId, String nome, String descricao, int alterados) {
	}

	public record GrupoPaginas(String nome, List<PaginaItem> paginas, int alterados) {
	}

	/** Modo de daltonismo como a tela precisa. */
	public record ModoDaltonismo(String valor, String nome, String descricao) {
	}

	/** Produto da lista de escolha da campanha. */
	public record ProdutoEscolha(Long id, String nome, String imagem, boolean marcado) {
	}

	private static final String SECAO_CAMPANHAS = "campanhas";

	private final AparenciaService aparenciaService;
	private final PersonalizacaoService personalizacaoService;
	private final RecursosService recursosService;
	private final CampanhaService campanhaService;
	private final ProdutoService produtoService;
	private final FreteConfigService freteConfigService;
	private final CotacaoMelhorEnvio cotacaoMelhorEnvio;
	private final com.example.nazomocambique.service.FreteService freteService;

	public ConfiguracaoController(AparenciaService aparenciaService, PersonalizacaoService personalizacaoService,
			RecursosService recursosService, CampanhaService campanhaService, ProdutoService produtoService,
			FreteConfigService freteConfigService, CotacaoMelhorEnvio cotacaoMelhorEnvio,
			com.example.nazomocambique.service.FreteService freteService) {
		this.freteService = freteService;
		this.freteConfigService = freteConfigService;
		this.cotacaoMelhorEnvio = cotacaoMelhorEnvio;
		this.aparenciaService = aparenciaService;
		this.personalizacaoService = personalizacaoService;
		this.recursosService = recursosService;
		this.campanhaService = campanhaService;
		this.produtoService = produtoService;
	}

	@GetMapping
	public String tela(@RequestParam(required = false) String secao, @RequestParam(required = false) String editar,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate de,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate ate,
			Model model) {
		Secao atual = CatalogoPersonalizacao.secao(secao);
		if (atual == null) {
			atual = CatalogoPersonalizacao.secao("aparencia");
		}

		// nome -> hex (o primeiro é o padrão do projeto)
		Map<String, String> cores = new LinkedHashMap<>();
		cores.put("Preto (padrão)", "#0A0A0A");
		cores.put("Vermelho", "#C8102E");
		cores.put("Rosa", "#E0577C");
		cores.put("Laranja", "#E8590C");
		cores.put("Amarelo", "#FACC15");
		cores.put("Verde", "#1F7A4D");
		cores.put("Azul", "#1D4ED8");
		cores.put("Roxo", "#5B2A86");
		model.addAttribute("coresPredefinidas", cores);

		// Menu enxuto: 5 entradas. Textos e cores do site todo são duas abas da mesma entrada, e as páginas
		// (que são muitas) ficam atrás do índice "Editar uma página específica".
		String atualId = atual.id();
		boolean emPagina = "pagina".equals(atual.tipo());
		int alteradosPaginas = 0;
		for (Secao s : CatalogoPersonalizacao.secoes()) {
			if ("pagina".equals(s.tipo())) {
				alteradosPaginas += personalizacaoService.alteradosNaSecao(s);
			}
		}
		int alteradosGeral = personalizacaoService.alteradosNaSecao(CatalogoPersonalizacao.secao("textos"))
				+ personalizacaoService.alteradosNaSecao(CatalogoPersonalizacao.secao("cores"));
		model.addAttribute("menu", List.of(
				new ItemMenu("aparencia", "Cor principal e logo", "aparencia".equals(atualId), 0),
				new ItemMenu("recursos", "Recursos e acessibilidade", "recursos".equals(atualId), 0),
				new ItemMenu("campanhas", "Campanhas e coleções", "campanhas".equals(atualId), 0),
				new ItemMenu("frete", "Frete e entrega", "frete".equals(atualId), 0),
				new ItemMenu("cupons", "Cupons e parcerias", "cupons".equals(atualId), 0),
				new ItemMenu("textos", "Textos e cores do site todo",
						"textos".equals(atualId) || "cores".equals(atualId), alteradosGeral),
				new ItemMenu("paginas", "Editar uma página específica", "paginas".equals(atualId) || emPagina,
						alteradosPaginas)));
		model.addAttribute("secaoAtual", atual);

		Pagina pagina = atual.pagina();
		switch (atual.tipo()) {
			case "textos" -> model.addAttribute("gruposTexto", gruposTexto(CatalogoPersonalizacao.textosGerais()));
			case "cores" -> model.addAttribute("gruposCor", gruposCor(null));
			case "pagina" -> {
				model.addAttribute("grupoDaPagina", CatalogoPersonalizacao.grupoDaPagina(pagina.id()));
				model.addAttribute("gruposTexto", gruposTexto(pagina.grupos()));
				model.addAttribute("gruposCor", gruposCor(pagina));
			}
			case "recursos" -> model.addAttribute("modosDaltonismo", List.of(
					new ModoDaltonismo("protanopia", "Protanopia", "dificuldade com vermelho"),
					new ModoDaltonismo("deuteranopia", "Deuteranopia", "dificuldade com verde"),
					new ModoDaltonismo("tritanopia", "Tritanopia", "dificuldade com azul"),
					new ModoDaltonismo("acromatopsia", "Escala de cinza", "sem cores")));
			case "campanhas" -> carregarCampanhas(model, editar);
			case "frete" -> {
				model.addAttribute("frete", freteConfigService.obter());
				model.addAttribute("regrasFrete", freteConfigService.regras());
				model.addAttribute("transportadoras", FreteConfig.TRANSPORTADORAS);
				model.addAttribute("tokenConfigurado", cotacaoMelhorEnvio.configurado());
				model.addAttribute("plano", freteService.plano());
				model.addAttribute("planos", com.example.nazomocambique.model.PlanoLoja.values());
			}
			case "cupons" -> carregarCupons(model, editar, de, ate);
			case "indice" -> model.addAttribute("gruposPaginas", gruposDePaginas());
			default -> {
			}
		}
		if (List.of("recursos", "campanhas", "frete", "cupons", "indice").contains(atual.tipo())) {
			model.addAttribute("urlPrevia", null);
			return "admin/configuracoes";
		}
		// Página aberta na prévia: a própria página da seção, ou a vitrine para as seções do site todo
		String previa = pagina != null ? pagina.urlPrevia() : "/home";
		model.addAttribute("urlPrevia", previa);
		return "admin/configuracoes";
	}

	@PostMapping("/salvar")
	public String salvar(@RequestParam String corPrimaria,
			@RequestParam(value = "logo", required = false) MultipartFile logo,
			RedirectAttributes redirect) {
		try {
			aparenciaService.salvar(corPrimaria, logo);
			redirect.addFlashAttribute("sucesso", "Alterações salvas. A nova aparência já vale para todo o site.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível salvar as alterações. Tente novamente.");
		}
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/restaurar")
	public String restaurar(RedirectAttributes redirect) {
		try {
			aparenciaService.restaurarPadrao();
			redirect.addFlashAttribute("sucesso", "Cor e logo originais restaurados.");
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível restaurar o padrão. Tente novamente.");
		}
		return "redirect:/admin/configuracoes";
	}

	/** Grava os textos e cores de uma seção (todos os campos dela vêm no formulário, com o nome = chave). */
	@PostMapping("/personalizacao/salvar")
	public String salvarPersonalizacao(@RequestParam String secao, @RequestParam Map<String, String> valores,
			RedirectAttributes redirect) {
		Secao s = CatalogoPersonalizacao.secao(secao);
		if (s == null || !List.of("textos", "cores", "pagina").contains(s.tipo())) {
			return "redirect:/admin/configuracoes";
		}
		try {
			personalizacaoService.salvarSecao(s, valores);
			redirect.addFlashAttribute("sucesso", "\"" + s.nome() + "\" salvo. As mudanças já aparecem no site.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível salvar as alterações. Tente novamente.");
		}
		redirect.addAttribute("secao", s.id());
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/personalizacao/restaurar")
	public String restaurarPersonalizacao(@RequestParam String secao, RedirectAttributes redirect) {
		Secao s = CatalogoPersonalizacao.secao(secao);
		if (s == null || !List.of("textos", "cores", "pagina").contains(s.tipo())) {
			return "redirect:/admin/configuracoes";
		}
		try {
			personalizacaoService.restaurarSecao(s);
			redirect.addFlashAttribute("sucesso", "\"" + s.nome() + "\" voltou ao padrão.");
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível restaurar o padrão. Tente novamente.");
		}
		redirect.addAttribute("secao", s.id());
		return "redirect:/admin/configuracoes";
	}

	// ---------- cupons e parcerias ----------

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.CupomService cupomService;
	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.CupomConfigService cupomConfigService;

	private void carregarCupons(Model model, String editar, java.time.LocalDate de, java.time.LocalDate ate) {
		model.addAttribute("cuponsLigados", cupomConfigService != null && cupomConfigService.ligado());
		model.addAttribute("relatorioCupons", cupomService == null ? List.of() : cupomService.relatorio(de, ate));
		model.addAttribute("filtroDe", de);
		model.addAttribute("filtroAte", ate);
		com.example.nazomocambique.model.Cupom emEdicao = null;
		if (editar != null && editar.matches("\\d{1,18}") && cupomService != null) {
			emEdicao = cupomService.porId(Long.valueOf(editar)).orElse(null);
		}
		model.addAttribute("cupomEdicao", emEdicao);
		if (emEdicao != null) {
			model.addAttribute("cupomResumo", cupomService.resumoDe(emEdicao, de, ate));
			model.addAttribute("cupomPedidos", cupomService.pedidosDo(emEdicao, de, ate));
		}
	}

	@PostMapping("/cupons/chave")
	public String chaveCupons(@RequestParam(required = false) String ligado, RedirectAttributes redirect) {
		try {
			cupomConfigService.definir(ligado != null);
			redirect.addFlashAttribute("sucesso", ligado != null
					? "Cupons ligados: o campo aparece no checkout e o dashboard mostra as métricas."
					: "Cupons desligados: nenhum cupom é aceito no checkout.");
		} catch (Exception e) {
			redirect.addFlashAttribute("erro", "Não foi possível salvar. Tente novamente.");
		}
		redirect.addAttribute("secao", "cupons");
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/cupons/salvar")
	public String salvarCupom(@RequestParam(required = false) Long id, @RequestParam(defaultValue = "") String codigo,
			@RequestParam(defaultValue = "") String parceiro, @RequestParam(defaultValue = "") String descricao,
			@RequestParam(defaultValue = "PERCENTUAL") String tipo, @RequestParam(defaultValue = "") String valor,
			@RequestParam(defaultValue = "") String minimoPedido,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate validoDe,
			@RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate validoAte,
			@RequestParam(defaultValue = "") String limiteUsos, @RequestParam(defaultValue = "") String limitePorCliente,
			@RequestParam(defaultValue = "") String comissaoPercentual, @RequestParam(required = false) String ativo,
			RedirectAttributes redirect) {
		try {
			var c = cupomService.salvar(id, codigo, parceiro, descricao, tipo, valor(valor, null), valor(minimoPedido, null),
					validoDe, validoAte, inteiro(limiteUsos), inteiro(limitePorCliente), valor(comissaoPercentual, null),
					ativo != null);
			redirect.addFlashAttribute("sucesso", "Cupom " + c.getCodigo() + (id == null ? " criado." : " salvo."));
		} catch (NumberFormatException e) {
			redirect.addFlashAttribute("erro", "Confira os números do cupom: use só números (ex.: 10 ou 15,90).");
		} catch (com.example.nazomocambique.service.CupomService.CupomException | IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		redirect.addAttribute("secao", "cupons");
		if (id != null) redirect.addAttribute("editar", id);
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/cupons/{id}/alternar")
	public String alternarCupom(@org.springframework.web.bind.annotation.PathVariable Long id, RedirectAttributes redirect) {
		try {
			cupomService.alternarAtivo(id);
			redirect.addFlashAttribute("sucesso", "Situação do cupom atualizada.");
		} catch (com.example.nazomocambique.service.CupomService.CupomException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		redirect.addAttribute("secao", "cupons");
		return "redirect:/admin/configuracoes";
	}

	private static Integer inteiro(String texto) {
		return texto == null || texto.isBlank() ? null : Integer.valueOf(texto.trim());
	}

	// ---------- frete e entrega ----------

	@PostMapping("/frete/salvar")
	public String salvarFrete(@RequestParam(required = false) String melhorEnvio,
			@RequestParam(defaultValue = "sandbox") String ambiente, @RequestParam(defaultValue = "") String cepOrigem,
			@RequestParam(required = false) List<String> transportadoras,
			@RequestParam(defaultValue = "0") String acrescimo, @RequestParam(defaultValue = "0") String diasExtras,
			@RequestParam(required = false) String gratisSul, @RequestParam(required = false) String gratisDemais,
			@RequestParam(required = false) String valorPadrao, @RequestParam(required = false) String retirada,
			@RequestParam(defaultValue = "") String enderecoRetirada, @RequestParam(defaultValue = "") String plano,
			@RequestParam(required = false) String uberFlash,
			RedirectAttributes redirect) {
		try {
			BigDecimal extra = new BigDecimal(acrescimo.trim().replace(',', '.'));
			var atuais = freteConfigService.regras();
			var regras = new com.example.nazomocambique.model.RegrasFrete(valor(gratisSul, atuais.gratisSul()),
					valor(gratisDemais, atuais.gratisDemais()), valor(valorPadrao, atuais.valorPadrao()));
			if ("vitrine".equalsIgnoreCase(plano.trim()) && com.example.nazomocambique.service.TextosDinamicos
					.linkWhatsapp(personalizacaoService.texto("geral.whatsappNumero")) == null) {
				throw new IllegalArgumentException(
						"No plano Vitrine os pedidos vão para o WhatsApp: preencha o número do WhatsApp em Personalização › Geral antes.");
			}
			freteConfigService.salvar(new FreteConfig(melhorEnvio != null, ambiente, cepOrigem,
					new HashSet<>(transportadoras == null ? List.<String>of() : transportadoras), extra,
					Integer.parseInt(diasExtras.trim()), retirada != null, enderecoRetirada, plano,
					uberFlash != null), regras);
			redirect.addFlashAttribute("sucesso", "Frete salvo. As opções do checkout já seguem estas escolhas.");
		} catch (NumberFormatException e) {
			redirect.addFlashAttribute("erro", "Confira os valores em R$ e os dias extras: use só números.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível salvar o frete. Tente novamente.");
		}
		redirect.addAttribute("secao", "frete");
		return "redirect:/admin/configuracoes";
	}

	/** "1.234,50", "99,9" ou "99.90" viram BigDecimal; vazio mantém o valor atual. */
	static BigDecimal valor(String texto, BigDecimal atual) {
		if (texto == null || texto.isBlank()) return atual;
		String t = texto.trim().replace("R$", "").trim();
		if (t.contains(",")) t = t.replace(".", "").replace(',', '.');
		BigDecimal v = new BigDecimal(t);
		if (v.signum() < 0) throw new IllegalArgumentException("Os valores de frete não podem ser negativos.");
		return v;
	}

	@PostMapping("/frete/restaurar")
	public String restaurarFrete(RedirectAttributes redirect) {
		try {
			freteConfigService.restaurarPadrao();
			redirect.addFlashAttribute("sucesso", "Frete voltou ao padrão (Melhor Envio desligado).");
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível restaurar o frete. Tente novamente.");
		}
		redirect.addAttribute("secao", "frete");
		return "redirect:/admin/configuracoes";
	}

	/** Faz uma cotação de verdade (CEP de origem para o centro de São Paulo) e conta o que voltou, por transportadora. */
	@PostMapping("/frete/testar")
	public String testarFrete(RedirectAttributes redirect) {
		FreteConfig cfg = freteConfigService.obter();
		String origem = cfg.cepOrigem();
		if (!cotacaoMelhorEnvio.configurado()) {
			redirect.addFlashAttribute("erro", "O token ainda não está configurado: defina MELHOR_ENVIO_TOKEN no servidor (Render).");
		} else if (origem.length() != 8) {
			redirect.addFlashAttribute("erro", "Informe o CEP de origem antes de testar.");
		} else {
			try {
				var servicos = cotacaoMelhorEnvio.cotar(cfg.ambiente(), origem, "01310100", new Pacote(300, 25, 20, 4),
						new BigDecimal("100.00"));
				Map<String, Integer> porEmpresa = new LinkedHashMap<>();
				servicos.forEach(sv -> porEmpresa.merge(sv.empresa(), 1, Integer::sum));
				redirect.addFlashAttribute(servicos.isEmpty() ? "erro" : "sucesso", servicos.isEmpty()
						? "Conexão ok, mas nenhum serviço respondeu para esse CEP de origem. Confira o CEP e as transportadoras da sua conta."
						: "Conexão ok (" + (FreteConfig.PRODUCAO.equals(cfg.ambiente()) ? "produção" : "sandbox") + "): "
								+ servicos.size() + " serviço(s) responderam — " + porEmpresa.entrySet().stream()
										.map(e -> e.getKey() + " (" + e.getValue() + ")").collect(Collectors.joining(", ")) + ".");
			} catch (MelhorEnvioIndisponivelException e) {
				redirect.addFlashAttribute("erro", e.getMessage());
			}
		}
		redirect.addAttribute("secao", "frete");
		return "redirect:/admin/configuracoes";
	}

	// ---------- recursos e acessibilidade ----------

	@PostMapping("/recursos/salvar")
	public String salvarRecursos(@RequestParam(required = false) String noturno,
			@RequestParam(required = false) String favoritos, @RequestParam(required = false) String carrossel,
			@RequestParam(required = false) String acessBotao, @RequestParam(required = false) List<String> daltonismo,
			@RequestParam(required = false) String audio, @RequestParam(required = false) String contraste,
			@RequestParam(required = false) String fonte, @RequestParam(required = false) String animacoes,
			@RequestParam(defaultValue = "3") String parcelas, @RequestParam(defaultValue = "1.99") String jurosMensal,
			RedirectAttributes redirect) {
		try {
			Set<String> modos = new HashSet<>(daltonismo == null ? List.<String>of() : daltonismo);
			int vezes;
			try {
				vezes = Integer.parseInt(parcelas.trim());
			} catch (NumberFormatException e) {
				vezes = -1;
			}
			if (vezes < 1 || vezes > Recursos.PARCELAS_MAX) {
				throw new IllegalArgumentException("Parcelamento: use um número de 1 a " + Recursos.PARCELAS_MAX + ".");
			}
			java.math.BigDecimal juros;
			try {
				juros = new java.math.BigDecimal(jurosMensal.trim().replace(',', '.'));
			} catch (NumberFormatException e) {
				juros = null;
			}
			if (juros == null || juros.signum() < 0 || juros.compareTo(Recursos.JUROS_MAX) > 0) {
				throw new IllegalArgumentException("Juros do parcelamento: use um valor de 0 a " + Recursos.JUROS_MAX.toPlainString().replace('.', ',') + "% ao mês.");
			}
			recursosService.salvar(new Recursos(noturno != null, favoritos != null, carrossel != null, acessBotao != null,
					modos, audio != null, contraste != null, fonte != null, animacoes != null, vezes, juros));
			redirect.addFlashAttribute("sucesso", "Recursos salvos. As mudanças já valem para a loja.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível salvar os recursos. Tente novamente.");
		}
		redirect.addAttribute("secao", "recursos");
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/recursos/restaurar")
	public String restaurarRecursos(RedirectAttributes redirect) {
		try {
			recursosService.restaurarPadrao();
			redirect.addFlashAttribute("sucesso", "Recursos e acessibilidade voltaram ao padrão.");
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível restaurar o padrão. Tente novamente.");
		}
		redirect.addAttribute("secao", "recursos");
		return "redirect:/admin/configuracoes";
	}

	// ---------- campanhas e coleções ----------

	@PostMapping("/campanhas/salvar")
	public String salvarCampanha(@RequestParam(required = false) String id, @RequestParam String nome,
			@RequestParam(required = false) String texto, @RequestParam(required = false) String botao,
			@RequestParam String acento, @RequestParam(required = false) String slug,
			@RequestParam(required = false) String inicio, @RequestParam(required = false) String fim,
			@RequestParam(required = false) List<String> produtoIds, @RequestParam(required = false) String ativa,
			@RequestParam(required = false) String noCarrossel,
			@RequestParam(value = "imagem", required = false) MultipartFile imagem, RedirectAttributes redirect) {
		try {
			String produtos = produtoIds == null ? "" : String.join(",", produtoIds);
			Campanha c = campanhaService.salvar(id, nome, texto, botao, acento, slug, inicio, fim, produtos,
					ativa != null, noCarrossel != null, imagem);
			redirect.addFlashAttribute("sucesso", "Campanha \"" + c.nome() + "\" salva"
					+ (c.fixa() ? "." : ". A página está em " + c.link() + "."));
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
			if (id != null && !id.isBlank()) {
				redirect.addAttribute("editar", id);
			}
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível salvar a campanha. Tente novamente.");
		}
		redirect.addAttribute("secao", SECAO_CAMPANHAS);
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/campanhas/{id}/ativa")
	public String alternarCampanha(@PathVariable String id, @RequestParam boolean ativa, RedirectAttributes redirect) {
		try {
			campanhaService.definirAtiva(id, ativa);
			redirect.addFlashAttribute("sucesso", ativa ? "Campanha publicada." : "Campanha passou para rascunho e saiu do ar.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível alterar a campanha. Tente novamente.");
		}
		redirect.addAttribute("secao", SECAO_CAMPANHAS);
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/campanhas/{id}/excluir")
	public String excluirCampanha(@PathVariable String id, RedirectAttributes redirect) {
		try {
			campanhaService.excluir(id);
			redirect.addFlashAttribute("sucesso", "Campanha excluída.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível excluir a campanha. Tente novamente.");
		}
		redirect.addAttribute("secao", SECAO_CAMPANHAS);
		return "redirect:/admin/configuracoes";
	}

	@PostMapping("/campanhas/restaurar")
	public String restaurarCampanhas(RedirectAttributes redirect) {
		try {
			campanhaService.restaurarOriginais();
			redirect.addFlashAttribute("sucesso", "As três campanhas originais voltaram e as criadas por você foram apagadas.");
		} catch (Exception e) {
			e.printStackTrace();
			redirect.addFlashAttribute("erro", "Não foi possível restaurar as campanhas. Tente novamente.");
		}
		redirect.addAttribute("secao", SECAO_CAMPANHAS);
		return "redirect:/admin/configuracoes";
	}

	private List<GrupoPaginas> gruposDePaginas() {
		List<GrupoPaginas> grupos = new ArrayList<>();
		for (Map.Entry<String, List<String>> e : CatalogoPersonalizacao.gruposDePaginas().entrySet()) {
			List<PaginaItem> itens = new ArrayList<>();
			int total = 0;
			for (String id : e.getValue()) {
				CatalogoPersonalizacao.Pagina p = CatalogoPersonalizacao.pagina(id);
				int alterados = personalizacaoService.alteradosNaSecao(CatalogoPersonalizacao.secao("pg-" + id));
				total += alterados;
				itens.add(new PaginaItem("pg-" + id, p.nome(), p.descricao(), alterados));
			}
			grupos.add(new GrupoPaginas(e.getKey(), itens, total));
		}
		return grupos;
	}

	private void carregarCampanhas(Model model, String editar) {
		java.time.LocalDate hoje = CampanhaService.hoje();
		Campanha emEdicao = editar == null ? null : campanhaService.porId(editar).orElse(null);
		Set<Long> marcados = emEdicao == null ? Set.of() : new HashSet<>(emEdicao.idsProdutos());
		List<ProdutoEscolha> produtos = new ArrayList<>();
		for (Produto p : produtoService.listarTodos()) {
			if (p.isStatus()) {
				produtos.add(new ProdutoEscolha(p.getId(), p.getNome(), p.getImagemFrente() == null ? "" : "/img/" + p.getImagemFrente(),
						marcados.contains(p.getId())));
			}
		}
		model.addAttribute("campanhas", campanhaService.todas());
		model.addAttribute("hoje", hoje);
		model.addAttribute("emEdicao", emEdicao);
		model.addAttribute("produtosEscolha", produtos);
	}

	private List<GrupoTela> gruposTexto(List<Grupo> grupos) {
		List<GrupoTela> tela = new ArrayList<>();
		for (Grupo g : grupos) {
			List<CampoTela> campos = new ArrayList<>();
			for (Campo c : g.campos()) {
				campos.add(new CampoTela(c.chave(), c.rotulo(), c.padrao(), personalizacaoService.texto(c.chave()),
						c.longo(), c.opcional(), c.limite(), personalizacaoService.salvo(c.chave()) != null));
			}
			tela.add(new GrupoTela(g.nome(), campos));
		}
		return tela;
	}

	private List<GrupoCorTela> gruposCor(Pagina pagina) {
		String escopo = pagina == null ? CatalogoPersonalizacao.ESCOPO_GERAL : pagina.escopo();
		List<GrupoCorTela> tela = new ArrayList<>();
		for (GrupoCores g : CatalogoPersonalizacao.gruposDeCores(pagina != null)) {
			List<CorTela> itens = new ArrayList<>();
			int alterados = 0;
			for (ItemCor item : g.itens()) {
				String chave = CatalogoPersonalizacao.chaveCor(pagina == null ? null : pagina.id(), item.id());
				String salvo = personalizacaoService.salvo(chave);
				if (salvo != null) {
					alterados++;
				}
				itens.add(new CorTela(chave, item.rotulo(), salvo == null ? "" : salvo,
						PersonalizacaoService.regra(item, escopo, MARCA_COR, MARCA_CONTRASTE, MARCA_FILTRO)));
			}
			tela.add(new GrupoCorTela(g.nome(), itens, alterados));
		}
		return tela;
	}
}
