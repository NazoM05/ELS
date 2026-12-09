package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.CarrinhoSalvo;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
import com.example.nazomocambique.repository.ProdutoRepository;

/**
 * Carrinho na conta: o navegador manda produto, tamanho e quantidade; o servidor guarda só isso (limpo e com limites) e,
 * ao devolver, completa com nome, preço, foto e estoque ATUAIS (produto desativado sai do carrinho).
 */
@Service
public class CarrinhoContaService {

	static final int MAX_ITENS = 40;
	static final int MAX_QTD = 50;
	private static final Pattern TAMANHO = Pattern.compile("[A-Z0-9ÚÇ _./-]{1,20}");

	/** Item como o carrinho do navegador espera. */
	public record Item(String id, String nome, double preco, String tamanho, String imagem, int quantidade, Integer estoque) {
	}

	/** Entrada mínima vinda do navegador. */
	public record Entrada(Object id, Object tamanho, Object quantidade) {
	}

	private final CarrinhoSalvoRepository repositorio;
	private final ProdutoRepository produtoRepository;

	public CarrinhoContaService(CarrinhoSalvoRepository repositorio, ProdutoRepository produtoRepository) {
		this.repositorio = repositorio;
		this.produtoRepository = produtoRepository;
	}

	@Transactional(readOnly = true)
	public List<Item> obter(Long usuarioId) {
		return repositorio.findById(usuarioId).map(c -> completar(ler(c.getItens()))).orElse(List.of());
	}

	@Transactional
	public List<Item> salvar(Long usuarioId, List<Entrada> entradas) {
		Map<String, int[]> limpo = new LinkedHashMap<>();
		Map<String, String[]> chaves = new LinkedHashMap<>();
		if (entradas != null) {
			for (Entrada e : entradas) {
				if (limpo.size() >= MAX_ITENS || e == null) {
					continue;
				}
				String id = e.id() == null ? "" : String.valueOf(e.id()).trim();
				String tam = e.tamanho() == null ? "UNICO" : String.valueOf(e.tamanho()).trim().toUpperCase();
				int qtd;
				try {
					qtd = (int) Math.floor(Double.parseDouble(String.valueOf(e.quantidade())));
				} catch (NumberFormatException ex) {
					continue;
				}
				if (!id.matches("\\d{1,18}") || !TAMANHO.matcher(tam).matches() || qtd < 1) {
					continue;
				}
				String chave = id + "__" + tam;
				int[] atual = limpo.computeIfAbsent(chave, k -> new int[1]);
				atual[0] = Math.min(MAX_QTD, Math.max(atual[0], qtd));
				chaves.put(chave, new String[] { id, tam });
			}
		}
		if (limpo.isEmpty()) {
			limpar(usuarioId);
			return List.of();
		}
		StringBuilder sb = new StringBuilder();
		limpo.forEach((k, q) -> {
			String[] it = chaves.get(k);
			if (sb.length() > 0) sb.append(';');
			sb.append(it[0]).append(':').append(it[1].replace(";", "").replace(":", "")).append(':').append(q[0]);
		});
		CarrinhoSalvo c = repositorio.findById(usuarioId).orElseGet(CarrinhoSalvo::new);
		c.setUsuarioId(usuarioId);
		c.setItens(sb.length() > 4000 ? sb.substring(0, sb.lastIndexOf(";", 4000)) : sb.toString());
		c.setAtualizadoEm(LocalDateTime.now());
		repositorio.save(c);
		return completar(ler(c.getItens()));
	}

	@Transactional
	public void limpar(Long usuarioId) {
		if (repositorio.existsById(usuarioId)) {
			repositorio.deleteById(usuarioId);
		}
	}

	private static List<String[]> ler(String texto) {
		List<String[]> lista = new ArrayList<>();
		if (texto == null || texto.isBlank()) return lista;
		for (String parte : texto.split(";")) {
			String[] c = parte.split(":");
			if (c.length == 3) lista.add(c);
		}
		return lista;
	}

	private List<Item> completar(List<String[]> itens) {
		List<Item> saida = new ArrayList<>();
		for (String[] it : itens) {
			Long id;
			int qtd;
			try {
				id = Long.valueOf(it[0]);
				qtd = Integer.parseInt(it[2]);
			} catch (NumberFormatException e) {
				continue;
			}
			Produto p = produtoRepository.findById(id).orElse(null);
			if (p == null || !p.isStatus()) continue;
			String tam = it[1];
			if (!p.getTamanhosDisponiveis().isEmpty() && !p.getTamanhosDisponiveis().contains(tam)) continue;
			Integer estoque = p.getEstoque() == null ? null : p.getEstoque().get(tam);
			String imagem = p.getImagemFrente() == null || p.getImagemFrente().isBlank() ? "" : "/img/" + p.getImagemFrente();
			saida.add(new Item(String.valueOf(p.getId()), p.getNome(), p.getPrecoComDescontoOutlet(), tam, imagem,
					estoque == null ? qtd : Math.min(qtd, Math.max(estoque, 0)), estoque));
		}
		saida.removeIf(i -> i.quantidade() < 1);
		return saida;
	}
}
