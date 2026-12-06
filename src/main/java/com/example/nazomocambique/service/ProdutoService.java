
package com.example.nazomocambique.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.Ordenacao;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.repository.ProdutoRepository;

@Service
public class ProdutoService {

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private org.springframework.context.ApplicationEventPublisher eventos;

    /** Máximo de produtos por página na vitrine. */
    public static final int PRODUTOS_POR_PAGINA = 20;
   
    private ProdutoRepository produtoRepository;
    
    public ProdutoService(ProdutoRepository produtoRepository) {
    	this.produtoRepository = produtoRepository;
    }
    
    

    public List<Produto> listarTodos() {
        return produtoRepository.findAll();
    }
    
    public Produto buscarPorId(Long id) throws Exception {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new Exception("Produto com ID " + id + " não encontrado."));
    }

    public Produto salvarProduto(Produto produto) {
        if (produto.getPreco() < 0) {
            throw new IllegalArgumentException("O preço do produto não pode ser negativo");
        }
        return produtoRepository.save(produto);
    }



	public List<Produto> pesquisarPorNome(String termoPesquisa) {
		if(termoPesquisa.isBlank()) {
			return listarTodos();
		} else {
			return produtoRepository.findAllByNomeContainingIgnoreCase(termoPesquisa.trim());
		}
	}

	/**
	 * Catálogo da loja: termo (parte do nome), categoria e gênero, todos opcionais e combináveis.
	 * Filtrar por Masculino ou Feminino também traz os produtos Unissex.
	 * Devolve uma página de até {@value #PRODUTOS_POR_PAGINA} produtos. O índice é 0-based e é ajustado
	 * quando inválido: negativo vira a primeira página e além do fim vira a última.
	 */
	public Page<Produto> filtrar(String termo, Categoria categoria, Genero genero, int pagina) {
		return filtrar(termo, categoria, genero, Ordenacao.PADRAO, pagina);
	}

	/** Igual ao anterior, com a ordem da vitrine (padrão, novidades ou menor preço). */
	public Page<Produto> filtrar(String termo, Categoria categoria, Genero genero, Ordenacao ordenacao, int pagina) {
		return filtrar(termo, categoria, genero, ordenacao, pagina, false);
	}

	/** Catálogo segmentado: por padrão exclui Outlet; true retorna somente produtos Outlet. Nunca inclui coleções especiais. */
	public Page<Produto> filtrar(String termo, Categoria categoria, Genero genero, Ordenacao ordenacao, int pagina, boolean outlet) {
		return filtrar(termo, categoria, genero, ordenacao, pagina, outlet, null);
	}

	/**
	 * Catálogo de uma coleção especial (ex.: {@link Produto#COLECAO_VICE_CITY}): mesmos filtros da vitrine,
	 * mas só com produtos da coleção. Com colecao nulo é o catálogo normal, sem produtos de coleção.
	 */
	public Page<Produto> filtrar(String termo, Categoria categoria, Genero genero, Ordenacao ordenacao, int pagina,
			boolean outlet, String colecao) {
		return filtrarCategorias(termo, categoria == null ? List.of() : List.of(categoria), genero, ordenacao, pagina, outlet, colecao);
	}

	/** Igual ao anterior, com várias categorias ao mesmo tempo (lista vazia = todas). */
	public Page<Produto> filtrarCategorias(String termo, List<Categoria> categorias, Genero genero, Ordenacao ordenacao, int pagina,
			boolean outlet, String colecao) {
		Ordenacao ordem = ordenacao == null ? Ordenacao.PADRAO : ordenacao;
		String termoLimpo = (termo == null || termo.isBlank()) ? null : termo.trim();
		Genero g1 = genero;
		Genero g2 = genero == null ? null : Genero.UNISSEX;
		boolean todas = categorias == null || categorias.isEmpty();
		List<Categoria> lista = todas ? CATEGORIA_QUALQUER : categorias;
		int indice = Math.max(pagina, 0);
		Page<Produto> resultado = produtoRepository.filtrar(termoLimpo, lista, g1, g2,
				outlet, colecao, todas, PageRequest.of(indice, PRODUTOS_POR_PAGINA, ordem.getSort()));
		if (resultado.getTotalPages() > 0 && indice >= resultado.getTotalPages()) {
			resultado = produtoRepository.filtrar(termoLimpo, lista, g1, g2,
					outlet, colecao, todas, PageRequest.of(resultado.getTotalPages() - 1, PRODUTOS_POR_PAGINA, ordem.getSort()));
		}
		return resultado;
	}

	// "in" com lista vazia não é aceito por todo banco: quando é "todas", vai uma lista qualquer e o booleano ignora ela
	private static final List<Categoria> CATEGORIA_QUALQUER = List.of(Categoria.values()[0]);

	/** Resultado da busca da vitrine: a página e, quando a busca foi corrigida, o termo usado no lugar. */
	public record ResultadoBusca(Page<Produto> pagina, String termoCorrigido) {
	}

	/**
	 * Busca digitada na vitrine principal: procura em todos os produtos ativos (coleções e Outlet inclusive). Sem
	 * resultado, tenta de novo com a digitação corrigida (ver BuscaTolerante).
	 */
	public ResultadoBusca buscar(String termo, Categoria categoria, Genero genero, Ordenacao ordenacao, int pagina) {
		return buscarCategorias(termo, categoria == null ? List.of() : List.of(categoria), genero, ordenacao, pagina);
	}

	/** Igual ao anterior, com várias categorias (lista vazia = todas). */
	public ResultadoBusca buscarCategorias(String termo, List<Categoria> categorias, Genero genero, Ordenacao ordenacao, int pagina) {
		Ordenacao ordem = ordenacao == null ? Ordenacao.PADRAO : ordenacao;
		Genero g2 = genero == null ? null : Genero.UNISSEX;
		boolean todas = categorias == null || categorias.isEmpty();
		List<Categoria> lista = todas ? CATEGORIA_QUALQUER : categorias;
		int indice = Math.max(pagina, 0);
		String limpo = termo.trim();
		Page<Produto> resultado = produtoRepository.buscarEmTudo(limpo, lista, genero, g2, todas,
				PageRequest.of(indice, PRODUTOS_POR_PAGINA, ordem.getSort()));
		String corrigido = null;
		if (resultado.getTotalElements() == 0) {
			corrigido = BuscaTolerante.corrigir(limpo, produtoRepository.nomesAtivos());
			if (corrigido != null) {
				resultado = produtoRepository.buscarEmTudo(corrigido, lista, genero, g2, todas,
						PageRequest.of(0, PRODUTOS_POR_PAGINA, ordem.getSort()));
				if (resultado.getTotalElements() == 0) {
					corrigido = null;
				}
			}
		}
		if (resultado.getTotalPages() > 0 && indice >= resultado.getTotalPages()) {
			resultado = produtoRepository.buscarEmTudo(corrigido != null ? corrigido : limpo, lista, genero, g2, todas,
					PageRequest.of(resultado.getTotalPages() - 1, PRODUTOS_POR_PAGINA, ordem.getSort()));
		}
		return new ResultadoBusca(resultado, corrigido);
	}

	/** Tipos de peça que combinam com cada categoria, na ordem de preferência ("Complete o look"). */
	private static final Map<Categoria, List<Categoria>> COMBINA = combinacoes();

	private static Map<Categoria, List<Categoria>> combinacoes() {
		Map<Categoria, List<Categoria>> m = new java.util.EnumMap<>(Categoria.class);
		for (Categoria c : Categoria.values()) {
			m.put(c, List.of());
		}
		java.util.function.BiConsumer<String, String[]> por = (nome, outras) -> {
			Categoria c = Categoria.deTexto(nome);
			if (c != null) {
				List<Categoria> lista = new java.util.ArrayList<>();
				for (String o : outras) {
					Categoria x = Categoria.deTexto(o);
					if (x != null) lista.add(x);
				}
				m.put(c, List.copyOf(lista));
			}
		};
		por.accept("CAMISETA", new String[] { "CALCA", "BERMUDA", "ACESSORIOS", "JAQUETA" });
		por.accept("CAMISA", new String[] { "CALCA", "BERMUDA", "ACESSORIOS" });
		por.accept("MOLETOM", new String[] { "CALCA", "ACESSORIOS", "CAMISETA" });
		por.accept("JAQUETA", new String[] { "CALCA", "CAMISETA", "ACESSORIOS" });
		por.accept("CALCA", new String[] { "CAMISETA", "MOLETOM", "JAQUETA", "ACESSORIOS" });
		por.accept("BERMUDA", new String[] { "CAMISETA", "CAMISA", "ACESSORIOS" });
		por.accept("ACESSORIOS", new String[] { "CAMISETA", "MOLETOM", "CALCA" });
		por.accept("BLUSA", new String[] { "CALCA", "SAIA", "ACESSORIOS" });
		por.accept("SAIA", new String[] { "BLUSA", "CAMISETA", "ACESSORIOS" });
		por.accept("VESTIDO", new String[] { "ACESSORIOS", "JAQUETA" });
		return m;
	}

	/**
	 * "Complete o look": até {@code limite} peças da mesma coleção (ou do catálogo normal) que combinam com o produto,
	 * uma de cada tipo complementar primeiro, depois as do mesmo tipo. Mais vendidas na frente.
	 */
	@Transactional(readOnly = true)
	/** Os {@code quantidade} produtos cadastrados mais recentemente (ativos, fora do Outlet), para o carrossel Novidades. */
	public List<Produto> novidades(int quantidade) {
		return produtoRepository.maisRecentes(org.springframework.data.domain.PageRequest.of(0, Math.max(quantidade, 1)));
	}

	public List<Produto> completeOLook(Produto produto, int limite) {
		if (produto == null || produto.getId() == null) {
			return List.of();
		}
		List<Produto> candidatos = new java.util.ArrayList<>(
				produtoRepository.candidatosSugestao(produto.getColecao(), produto.getId()));
		candidatos.sort(java.util.Comparator.comparing((Produto p) -> p.getVendidas() == null ? 0 : p.getVendidas())
				.reversed().thenComparing(Produto::getId));
		List<Categoria> ordem = COMBINA.getOrDefault(produto.getCategoria(), List.of());
		List<Produto> escolhidos = new java.util.ArrayList<>();
		// 1) um de cada tipo que combina, na ordem de preferência
		for (Categoria c : ordem) {
			candidatos.stream().filter(p -> p.getCategoria() == c && !escolhidos.contains(p)).findFirst()
					.ifPresent(escolhidos::add);
			if (escolhidos.size() >= limite) return escolhidos;
		}
		// 2) mais peças dos tipos que combinam, 3) do mesmo tipo, 4) qualquer outra
		for (int etapa = 0; etapa < 3 && escolhidos.size() < limite; etapa++) {
			for (Produto p : candidatos) {
				if (escolhidos.size() >= limite) break;
				if (escolhidos.contains(p)) continue;
				boolean combina = ordem.contains(p.getCategoria());
				boolean mesmo = p.getCategoria() == produto.getCategoria();
				if ((etapa == 0 && combina) || (etapa == 1 && mesmo) || etapa == 2) {
					escolhidos.add(p);
				}
			}
		}
		return escolhidos;
	}

	/** Tamanho com pouco estoque, para o alerta do dashboard. */
	public record EstoqueBaixo(Long produtoId, String produto, String tamanho, int quantidade) {
		public boolean esgotado() {
			return quantidade <= 0;
		}
	}

	/** Tamanhos de produtos ativos com {@code limite} unidades ou menos (esgotados primeiro). */
	@Transactional(readOnly = true)
	public List<EstoqueBaixo> estoqueBaixo(int limite) {
		List<EstoqueBaixo> lista = new java.util.ArrayList<>();
		for (Produto p : produtoRepository.findAll()) {
			if (!p.isStatus() || p.getEstoque() == null) continue;
			for (String tamanho : p.getTamanhosDisponiveis()) {
				Integer q = p.getEstoque().get(tamanho);
				int qtd = q == null ? 0 : q;
				if (qtd <= limite) {
					lista.add(new EstoqueBaixo(p.getId(), p.getNome(), tamanho, qtd));
				}
			}
		}
		lista.sort(java.util.Comparator.comparingInt(EstoqueBaixo::quantidade).thenComparing(EstoqueBaixo::produto));
		return lista;
	}

	/**
	 * Salva o que veio dos formulários de cadastro e edição.
	 * Na edição, carrega o produto do banco e atualiza só os campos do formulário, para não
	 * perder dados que a tela não envia (vendidas, visualizações, data de criação).
	 */
	@Transactional
	public Produto salvarFormulario(Produto form) throws Exception {
		if (form.getCategoria() == null || form.getGenero() == null) {
			throw new IllegalArgumentException("Informe a categoria e o gênero do produto.");
		}
		if (form.isOutlet()) {
			if (form.getDescontoOutlet() == null || form.getDescontoOutlet() < 1 || form.getDescontoOutlet() > 100) {
				throw new IllegalArgumentException("O desconto do Outlet deve estar entre 1% e 100%.");
			}
		} else {
			form.setDescontoOutlet(null);
		}
		Map<String, Integer> estoque = estoqueDosTamanhosMarcados(form);
		if (form.getId() == null) {
			form.setEstoque(estoque);
			return salvarProduto(form);
		}
		Produto atual = buscarPorId(form.getId());
		// Tamanhos esgotados antes da edição: os que voltarem a ter estoque disparam o "Avise-me quando chegar"
		java.util.Set<String> esgotadosAntes = new java.util.HashSet<>();
		for (String t : atual.getTamanhosDisponiveis()) {
			Integer q = atual.getEstoque() == null ? null : atual.getEstoque().get(t);
			if (q == null || q <= 0) esgotadosAntes.add(t);
		}
		atual.setNome(form.getNome());
		atual.setPreco(form.getPreco());
		atual.setCor(form.getCor());
		atual.setTipo(form.getTipo());
		atual.setCategoria(form.getCategoria());
		atual.setGenero(form.getGenero());
		atual.setTamanho(form.getTamanho());
		atual.setStatus(form.isStatus());
		atual.setOutlet(form.isOutlet());
		atual.setDescontoOutlet(form.isOutlet() ? form.getDescontoOutlet() : null);
		atual.setDescricao(form.getDescricao());
		// Imagens: só troca a que veio preenchida (arquivo novo enviado). Vazio/nulo significa
		// "não alterada", então a imagem já salva no produto é mantida.
		atual.setImagemFrente(manterSeVazio(form.getImagemFrente(), atual.getImagemFrente()));
		atual.setImagemCostas(manterSeVazio(form.getImagemCostas(), atual.getImagemCostas()));
		atual.setImagemModelo(manterSeVazio(form.getImagemModelo(), atual.getImagemModelo()));
		atual.setImagemGuiaTamanhos(manterSeVazio(form.getImagemGuiaTamanhos(), atual.getImagemGuiaTamanhos()));
		atual.getEstoque().clear();
		atual.getEstoque().putAll(estoque);
		Produto salvo = salvarProduto(atual);
		java.util.Set<String> repostos = new java.util.TreeSet<>();
		for (String t : esgotadosAntes) {
			Integer q = estoque.get(t);
			if (q != null && q > 0) repostos.add(t);
		}
		if (!repostos.isEmpty() && eventos != null && salvo.isStatus()) {
			eventos.publishEvent(new ReposicaoEstoqueEvent(salvo.getId(), repostos));
		}
		return salvo;
	}

	// Valor novo se informado; senão o que já estava salvo
	private String manterSeVazio(String novo, String atual) {
		return (novo == null || novo.isBlank()) ? atual : novo;
	}

	// Mantém só o estoque dos tamanhos marcados (quantidade vazia ou negativa é ignorada/zerada)
	private Map<String, Integer> estoqueDosTamanhosMarcados(Produto form) {
		Map<String, Integer> resultado = new LinkedHashMap<>();
		if (form.getEstoque() == null) {
			return resultado;
		}
		for (String t : form.getTamanhosDisponiveis()) {
			Integer q = form.getEstoque().get(t);
			if (q != null) {
				resultado.put(t, Math.max(q, 0));
			}
		}
		return resultado;
	}

	/** Conta uma visita à página do produto e devolve o produto já atualizado. */
	@Transactional
	public Produto registrarVisualizacao(Long id) throws Exception {
		produtoRepository.incrementarVisualizacoes(id);
		return buscarPorId(id);
	}

	/** Produtos ativos com esses ids, na ordem pedida (ids que não existem ou estão inativos ficam de fora). */
	public java.util.List<Produto> ativosPorIds(java.util.List<Long> ids) {
		java.util.Map<Long, Produto> porId = new java.util.HashMap<>();
		for (Produto p : produtoRepository.findAllById(ids)) {
			porId.put(p.getId(), p);
		}
		java.util.List<Produto> lista = new java.util.ArrayList<>();
		for (Long id : ids) {
			Produto p = porId.get(id);
			if (p != null && p.isStatus()) {
				lista.add(p);
			}
		}
		return lista;
	}
}
