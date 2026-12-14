package com.example.nazomocambique.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.Ordenacao;
import com.example.nazomocambique.model.Paginacao;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.service.CampanhaService;
import com.example.nazomocambique.service.PedidoService;
import com.example.nazomocambique.service.RecursosService;
import com.example.nazomocambique.service.TextosDinamicos;
import com.example.nazomocambique.service.ProdutoService;
import com.example.nazomocambique.model.Campanha;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Controller 
public class PageController {

	static final int QUANTIDADE_NOVIDADES = 15;

	ProdutoService produtoService;
	CampanhaService campanhaService;
	RecursosService recursosService;
	public PageController (ProdutoService produtoService, CampanhaService campanhaService, RecursosService recursosService) {
		this.produtoService = produtoService;
		this.campanhaService = campanhaService;
		this.recursosService = recursosService;
	}

	/** Faixa/banner da coleção com {parcelas}, {freteSul}... já trocados pelos valores das Configurações. */
	private Campanha comTextos(Campanha c) {
		return TextosDinamicos.aplicar(c, PedidoService.regrasFrete(), recursosService.obter().parcelas());
	}

	@GetMapping({"/", "/home"})
	public String home(@RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria,
			@RequestParam(required = false) String genero,
			@RequestParam(required = false) String ordem,
			@RequestParam(required = false) String pagina, Model model, java.security.Principal principal,
			RedirectAttributes redirect) {
		// Easter egg: a frase secreta abre a Sessão da Matilha em vez da vitrine
		if (com.example.nazomocambique.model.SessaoMatilha.ehAFrase(busca)) {
			java.util.Random sorte = new java.util.Random();
			var resenhas = com.example.nazomocambique.model.SessaoMatilha.sortear(sorte);
			model.addAttribute("resenhas", resenhas);
			model.addAttribute("outrosFilmes", com.example.nazomocambique.model.SessaoMatilha.outros(resenhas));
			model.addAttribute("curiosidade", com.example.nazomocambique.model.SessaoMatilha.curiosidade(sorte));
			model.addAttribute("resenhista", com.example.nazomocambique.model.SessaoMatilha.RESENHISTA);
			return "sessao-matilha";
		}
		// Buscou o nome de uma categoria ("calças", "moletons"...): abre a vitrine com essa categoria marcada no filtro
		Categoria pelaBusca = (categoria == null || categoria.isBlank()) ? Categoria.daBusca(busca) : null;
		if (pelaBusca != null) {
			redirect.addAttribute("categoria", pelaBusca.name());
			if (genero != null && !genero.isBlank()) redirect.addAttribute("genero", genero);
			if (ordem != null && !ordem.isBlank()) redirect.addAttribute("ordem", ordem);
			return "redirect:/home";
		}
		carregarCatalogo(model, "/home", busca, categoria, genero, ordem, pagina);
		carregarAvisoPerfil(model, principal);
		// Carrossel "Novidades": só na primeira página da home, sem busca nem filtro
		boolean semFiltro = (busca == null || busca.isBlank()) && (categoria == null || categoria.isBlank())
				&& (genero == null || genero.isBlank()) && (ordem == null || ordem.isBlank());
		if (semFiltro && numeroDaPagina(pagina) == 1) {
			model.addAttribute("novidades", produtoService.novidades(QUANTIDADE_NOVIDADES));
		}
		return "berzerk";
	}
	
	@GetMapping("/colecao/vice-city")
	public String colecaoViceCity(@RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria,
			@RequestParam(required = false) String genero,
			@RequestParam(required = false) String ordem,
			@RequestParam(required = false) String pagina, Model model) {
		return colecao(model, "/colecao/vice-city", "vice-city", "Coleção Vice City", Produto.COLECAO_VICE_CITY,
				busca, categoria, genero, ordem, pagina);
	}

	@GetMapping("/colecao/tricolor")
	public String colecaoTricolor(@RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria,
			@RequestParam(required = false) String genero,
			@RequestParam(required = false) String ordem,
			@RequestParam(required = false) String pagina, Model model) {
		return colecao(model, "/colecao/tricolor", "tricolor", "Imortal Tricolor", Produto.COLECAO_TRICOLOR,
				busca, categoria, genero, ordem, pagina);
	}

	@GetMapping("/colecao/urban-culture")
	public String colecaoUrbanCulture(@RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria,
			@RequestParam(required = false) String genero,
			@RequestParam(required = false) String ordem,
			@RequestParam(required = false) String pagina, Model model) {
		return colecao(model, "/colecao/urban-culture", "urban-culture", "Nazo · Urban Culture Oversized",
				Produto.COLECAO_URBAN_CULTURE, busca, categoria, genero, ordem, pagina);
	}

	/** Página de uma coleção especial: mesma vitrine, só com os produtos da coleção (acesso público). */
	private String colecao(Model model, String caminho, String slug, String titulo, String colecao, String busca,
			String categoria, String genero, String ordem, String pagina) {
		carregarCatalogo(model, caminho, busca, categoria, genero, ordem, pagina, false, colecao);
		model.addAttribute("paginaColecao", true);
		// Faixa da coleção: nome, frase e foto vêm da campanha fixa (editável em Configurações > Campanhas e coleções)
		Campanha faixa = comTextos(campanhaService.fixaPorSlug(slug).orElse(null));
		model.addAttribute("faixaColecao", faixa);
		model.addAttribute("colecaoTitulo", faixa != null ? faixa.nome() : titulo);
		model.addAttribute("colecaoCaminho", caminho);
		model.addAttribute("colecaoTema", colecao.equals(Produto.COLECAO_TRICOLOR) ? "tricolor" : "padrao");
		return "berzerk";
	}

	/**
	 * Página de uma campanha criada em Configurações > Campanhas: mostra os produtos escolhidos pelo admin
	 * (sem mexer no catálogo deles). Só existe enquanto a campanha está no ar; as coleções fixas acima têm rota própria.
	 */
	@GetMapping("/colecao/{slug}")
	public String colecaoCampanha(@PathVariable String slug, @RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria, @RequestParam(required = false) String genero,
			Model model) {
		Campanha campanha = campanhaService.paginaNoAr(slug)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		String termo = busca == null ? "" : busca.trim();
		List<Categoria> cats = Categoria.listaDeTexto(categoria);
		Genero gen = Genero.deTexto(genero);
		String termoMinusculo = termo.toLowerCase();
		List<Produto> produtos = produtoService.ativosPorIds(campanha.idsProdutos()).stream()
				.filter(p -> termo.isEmpty() || (p.getNome() != null && p.getNome().toLowerCase().contains(termoMinusculo)))
				.filter(p -> cats.isEmpty() || cats.contains(p.getCategoria()))
				.filter(p -> gen == null || p.getGenero() == gen || p.getGenero() == Genero.UNISSEX)
				.toList();

		String caminho = campanha.link();
		Map<String, String> filtros = new LinkedHashMap<>();
		filtros.put("busca", termo);
		filtros.put("categoria", juntar(cats));
		filtros.put("genero", gen == null ? null : gen.name());
		model.addAttribute("listaProdutos", produtos);
		model.addAttribute("paginacao", new Paginacao(1, 1, produtos.size(), caminho, filtros));
		model.addAttribute("busca", termo);
		model.addAttribute("categoriasSelecionadas", cats);
		model.addAttribute("generoSelecionado", gen);
		model.addAttribute("ordem", Ordenacao.PADRAO);
		model.addAttribute("filtrosAtivos", !termo.isEmpty() || !cats.isEmpty() || gen != null);
		model.addAttribute("paginaColecao", true);
		model.addAttribute("colecaoTitulo", campanha.nome());
		model.addAttribute("colecaoCaminho", caminho);
		model.addAttribute("colecaoTema", "padrao");
		model.addAttribute("campanhaAtual", comTextos(campanha));
		model.addAttribute("faixaColecao", comTextos(campanha));
		return "berzerk";
	}

	@GetMapping("/outlet")
	public String outlet(@RequestParam(required = false) String busca,
			@RequestParam(required = false) String categoria,
			@RequestParam(required = false) String genero,
			@RequestParam(required = false) String ordem,
			@RequestParam(required = false) String pagina, Model model) {
		carregarCatalogo(model, "/outlet", busca, categoria, genero, ordem, pagina, true);
		model.addAttribute("paginaOutlet", true);
		return "berzerk";
	}

	@ModelAttribute("categorias")
	public Categoria[] categorias() {
		return Categoria.values();
	}

	@ModelAttribute("generosFiltro")
	public List<Genero> generosFiltro() {
		return List.of(Genero.MASCULINO, Genero.FEMININO);
	}

	private void carregarCatalogo(Model model, String caminho, String busca, String categoriaTexto,
			String generoTexto, String ordemTexto, String paginaTexto) {
		carregarCatalogo(model, caminho, busca, categoriaTexto, generoTexto, ordemTexto, paginaTexto, false);
	}

	private void carregarCatalogo(Model model, String caminho, String busca, String categoriaTexto,
			String generoTexto, String ordemTexto, String paginaTexto, boolean outlet) {
		carregarCatalogo(model, caminho, busca, categoriaTexto, generoTexto, ordemTexto, paginaTexto, outlet, null);
	}

	private void carregarCatalogo(Model model, String caminho, String busca, String categoriaTexto,
			String generoTexto, String ordemTexto, String paginaTexto, boolean outlet, String colecao) {
		String termo = busca == null ? "" : busca.trim();
		List<Categoria> categorias = Categoria.listaDeTexto(categoriaTexto);
		Genero genero = Genero.deTexto(generoTexto);
		Ordenacao ordem = Ordenacao.deTexto(ordemTexto);
		Page<Produto> pagina;
		String buscaCorrigida = null;
		if (!termo.isEmpty() && colecao == null && !outlet) {
			// Busca na vitrine principal: procura em tudo (coleções e Outlet) e corrige erro de digitação
			var resultado = produtoService.buscarCategorias(termo, categorias, genero, ordem, numeroDaPagina(paginaTexto) - 1);
			pagina = resultado.pagina();
			buscaCorrigida = resultado.termoCorrigido();
		} else {
			pagina = produtoService.filtrarCategorias(termo, categorias, genero, ordem, numeroDaPagina(paginaTexto) - 1, outlet, colecao);
		}
		model.addAttribute("buscaCorrigida", buscaCorrigida);

		Map<String, String> filtros = new LinkedHashMap<>();
		filtros.put("busca", termo);
		filtros.put("categoria", juntar(categorias));
		filtros.put("genero", genero == null ? null : genero.name());
		filtros.put("ordem", ordem == Ordenacao.PADRAO ? null : ordem.getParametro());

		model.addAttribute("listaProdutos", pagina.getContent());
		model.addAttribute("paginacao", new Paginacao(pagina.getNumber() + 1, pagina.getTotalPages(),
				pagina.getTotalElements(), caminho, filtros));
		model.addAttribute("busca", termo);
		model.addAttribute("categoriasSelecionadas", categorias);
		model.addAttribute("generoSelecionado", genero);
		model.addAttribute("ordem", ordem);
		model.addAttribute("filtrosAtivos", !termo.isEmpty() || !categorias.isEmpty() || genero != null
				|| ordem != Ordenacao.PADRAO);
	}

	/** Categorias escolhidas no formato da URL ("CALCA,CAMISETA"); nenhuma = null (sem o parâmetro). */
	private static String juntar(List<Categoria> categorias) {
		return categorias.isEmpty() ? null
				: String.join(",", categorias.stream().map(Categoria::name).toList());
	}

	private int numeroDaPagina(String texto) {
		if (texto == null || texto.isBlank()) {
			return 1;
		}
		try {
			return Math.max(Integer.parseInt(texto.trim()), 1);
		} catch (NumberFormatException e) {
			return 1;
		}
	}
  
	
  @GetMapping({"/pesquisa"})
  public String pesquisa(@RequestParam Optional<String> p, @RequestParam(required = false) String origem,
      RedirectAttributes redirect, Model model, jakarta.servlet.http.HttpServletResponse response) {
    String termo = p.map(String::trim).orElse("");
    if (com.example.nazomocambique.model.SessaoMatilha.ehAFrase(termo)) {
      redirect.addAttribute("busca", termo);
      return "redirect:/home";
    }
    Categoria pelaBusca = Categoria.daBusca(termo);
    if (pelaBusca != null) {
      redirect.addAttribute("categoria", pelaBusca.name());
      return "redirect:/home";
    }
    // Vindo da página 404 sem nenhum produto: volta para ela dizendo o que não foi encontrado
    if ("404".equals(origem) && !termo.isEmpty()
        && produtoService.buscarCategorias(termo, List.of(), null, null, 0).pagina().isEmpty()) {
      response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
      model.addAttribute("buscaNaoEncontrada", termo.length() > 80 ? termo.substring(0, 80) : termo);
      return "error/404";
    }
    if (!termo.isEmpty()) redirect.addAttribute("busca", termo);
    return "redirect:/home";
  }

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.AvaliacaoService avaliacaoService;
	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.ContaService contaService;
	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.EnderecoService enderecoService;

	/** Cliente logado com perfil incompleto: a home mostra o convite para completar (promoções e campanhas). */
	private void carregarAvisoPerfil(Model model, java.security.Principal principal) {
		if (principal == null || contaService == null || enderecoService == null) return;
		try {
			contaService.buscarPorUsername(principal.getName())
					.filter(u -> u.getRole() == null || "ROLE_USUARIO".equals(u.getRole()))
					.map(u -> com.example.nazomocambique.model.CompletudePerfil.de(u, enderecoService.listar(u.getId()).size()))
					.filter(c -> !c.isCompleto())
					.ifPresent(c -> model.addAttribute("avisoPerfil", c));
		} catch (RuntimeException e) {
			// o aviso é só um convite: se falhar, a home abre normalmente
		}
	}

	@GetMapping("/detalhes/{id}")
	public String detalhes(@PathVariable Long id, Model model, java.security.Principal principal) {
		try {
			Produto produto = produtoService.registrarVisualizacao(id);
			model.addAttribute("produto", produto);
			model.addAttribute("siteBaseUrl", ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString());
			
			// "Complete o look": peças da mesma coleção que combinam com esta (calça para camiseta, boné para moletom...)
			model.addAttribute("produtosRecomendados", produtoService.completeOLook(produto, 4));
			// Avaliações reais (só as aprovadas aparecem) e se o cliente logado pode avaliar
			if (avaliacaoService != null && produto != null) {
				model.addAttribute("avaliacaoResumo", avaliacaoService.resumo(produto.getId()));
				model.addAttribute("avaliacoes", avaliacaoService.aprovadas(produto.getId()));
				var usuario = principal == null || contaService == null ? null
						: contaService.buscarPorUsername(principal.getName()).orElse(null);
				model.addAttribute("avaliacaoCliente", avaliacaoService.doCliente(produto.getId(), usuario));
			}
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("produtosRecomendados", List.of());
		}
		return "detalhes";
	}
	
	// Lista de desejos: a página só entrega o esqueleto; os itens vêm do localStorage (jshome.js)
	@GetMapping("/favoritos")
	public String favoritos(Model model) {
		// O topo desta página não mostra o atalho do coração (ela já é a lista de desejos)
		model.addAttribute("paginaFavoritos", true);
		return "favoritos";
	}

	@GetMapping("/login")
	public String login(Model model) {
		return "login";
	}
}