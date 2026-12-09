package com.example.nazomocambique.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Prévia das páginas de erro, só para o admin (/admin/** exige ADMIN no SecurityConfig).
 * As páginas 400, 401, 404, 405, 413 e 500 não têm endereço próprio: o Spring Boot as mostra quando o erro acontece.
 * Aqui dá para abrir cada uma a qualquer hora (ex.: na apresentação), com o mesmo código de status.
 */
@Controller
public class PreviaErroController {

	@GetMapping("/admin/previa-erro/{codigo}")
	public String previa(@PathVariable String codigo, Model model, HttpServletResponse response) {
		switch (codigo) {
		case "400":
			response.setStatus(HttpStatus.BAD_REQUEST.value());
			return "error/400";
		case "401":
			response.setStatus(HttpStatus.UNAUTHORIZED.value());
			return "error/401";
		case "403":
			response.setStatus(HttpStatus.FORBIDDEN.value());
			model.addAttribute("formularioExpirado", false);
			return "acesso-negado";
		case "404":
			response.setStatus(HttpStatus.NOT_FOUND.value());
			return "error/404";
		case "405":
			response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
			return "error/405";
		case "413":
			response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
			return "error/413";
		case "500":
			response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
			return "error/500";
		default:
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
	}
}
