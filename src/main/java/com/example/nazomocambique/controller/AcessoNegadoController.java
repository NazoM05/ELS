package com.example.nazomocambique.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Para onde vai quem está logado mas tenta abrir uma página que o seu perfil não permite — e quem enviou um
 * formulário com o token de segurança (CSRF) vencido (motivo=csrf).
 */
@Controller
public class AcessoNegadoController {

	@GetMapping("/acesso-negado")
	@ResponseStatus(HttpStatus.FORBIDDEN)
	public String acessoNegado(@RequestParam(name = "motivo", required = false) String motivo, Model model) {
		model.addAttribute("formularioExpirado", "csrf".equals(motivo));
		return "acesso-negado";
	}
}
