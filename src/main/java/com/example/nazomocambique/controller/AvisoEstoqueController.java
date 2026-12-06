package com.example.nazomocambique.controller;

import java.time.Duration;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.securityconfig.LimitadorTentativas;
import com.example.nazomocambique.service.AvisoEstoqueService;

import jakarta.servlet.http.HttpServletRequest;

/** Formulário "Avise-me quando chegar" da página do produto (aberto a visitantes, com limite por IP). */
@Controller
public class AvisoEstoqueController {

	private final AvisoEstoqueService avisos;
	private final LimitadorTentativas limite = new LimitadorTentativas(20, Duration.ofHours(1));

	public AvisoEstoqueController(AvisoEstoqueService avisos) {
		this.avisos = avisos;
	}

	@PostMapping("/produto/{id}/avise-me")
	public String aviseMe(@PathVariable Long id, @RequestParam(defaultValue = "") String tamanho,
			@RequestParam(defaultValue = "") String email, HttpServletRequest request, RedirectAttributes redirect) {
		if (!limite.registrar(request.getRemoteAddr())) {
			redirect.addFlashAttribute("avisoErro", "Muitos pedidos de aviso seguidos. Tente de novo mais tarde.");
		} else {
			try {
				redirect.addFlashAttribute("avisoOk", avisos.registrar(id, tamanho, email));
			} catch (IllegalArgumentException e) {
				redirect.addFlashAttribute("avisoErro", e.getMessage());
				redirect.addFlashAttribute("avisoEmail", email);
			}
		}
		return "redirect:/detalhes/" + id + "#avise-me";
	}
}
