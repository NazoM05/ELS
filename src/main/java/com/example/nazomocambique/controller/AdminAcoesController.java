package com.example.nazomocambique.controller;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.nazomocambique.model.Paginacao;
import com.example.nazomocambique.service.RegistroAdminService;

/** Admin › Ações no painel: quem mudou o quê e quando (produtos, configurações, cupons, avaliações, pedidos...). */
@Controller
public class AdminAcoesController {

	private final RegistroAdminService registro;

	public AdminAcoesController(RegistroAdminService registro) {
		this.registro = registro;
	}

	@GetMapping("/admin/acoes")
	public String acoes(@RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "1") int pagina, Model model) {
		var resultado = registro.buscar(busca, pagina - 1);
		model.addAttribute("registros", resultado.getContent());
		model.addAttribute("busca", busca);
		model.addAttribute("pagina", resultado.getNumber() + 1);
		model.addAttribute("totalPaginas", Math.max(1, resultado.getTotalPages()));
		model.addAttribute("total", resultado.getTotalElements());
		model.addAttribute("paginacao", new Paginacao(resultado.getNumber() + 1, Math.max(1, resultado.getTotalPages()),
				resultado.getTotalElements(), "/admin/acoes", Map.of("busca", busca.trim())));
		return "admin/acoes";
	}
}
