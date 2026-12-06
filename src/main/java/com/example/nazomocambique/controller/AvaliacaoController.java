package com.example.nazomocambique.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.service.AvaliacaoService;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.ProdutoService;

/** Avaliação enviada pelo cliente (página do produto) e moderação no admin. */
@Controller
public class AvaliacaoController {

	private final AvaliacaoService avaliacoes;
	private final ContaService conta;
	private final ProdutoService produtos;

	public AvaliacaoController(AvaliacaoService avaliacoes, ContaService conta, ProdutoService produtos) {
		this.avaliacoes = avaliacoes;
		this.conta = conta;
		this.produtos = produtos;
	}

	@PostMapping("/produto/{id}/avaliar")
	public String avaliar(@PathVariable Long id, @RequestParam(defaultValue = "0") int nota,
			@RequestParam(defaultValue = "") String comentario, Principal principal, RedirectAttributes redirect) {
		Usuario u = conta.buscarPorUsername(principal.getName()).orElse(null);
		try {
			if (u == null) {
				throw new IllegalArgumentException("Entre na sua conta para avaliar.");
			}
			avaliacoes.avaliar(id, u, nota, comentario);
			redirect.addFlashAttribute("avaliacaoOk", "Obrigado! Sua avaliação aparece aqui assim que for revisada pela equipe.");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("avaliacaoErro", e.getMessage());
			redirect.addFlashAttribute("avaliacaoComentario", comentario);
		}
		return "redirect:/detalhes/" + id + "#avaliacoes";
	}

	@GetMapping("/admin/avaliacoes")
	public String moderacao(Model model) {
		var nomes = new java.util.HashMap<Long, String>();
		for (var p : produtos.listarTodos()) {
			nomes.put(p.getId(), p.getNome());
		}
		model.addAttribute("pendentes", avaliacoes.pendentes());
		model.addAttribute("moderadas", avaliacoes.recentesModeradas());
		model.addAttribute("nomesProdutos", nomes);
		return "admin/avaliacoes";
	}

	@PostMapping("/admin/avaliacoes/{id}/{acao}")
	public String moderar(@PathVariable Long id, @PathVariable String acao, RedirectAttributes redirect) {
		if (!"aprovar".equals(acao) && !"recusar".equals(acao)) {
			return "redirect:/admin/avaliacoes";
		}
		try {
			avaliacoes.moderar(id, "aprovar".equals(acao));
			redirect.addFlashAttribute("sucesso", "aprovar".equals(acao) ? "Avaliação publicada na loja." : "Avaliação recusada (não aparece na loja).");
		} catch (IllegalArgumentException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		return "redirect:/admin/avaliacoes";
	}
}
