package com.example.nazomocambique.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.nazomocambique.service.CarrinhoContaService;
import com.example.nazomocambique.service.ContaService;

/** Carrinho na conta (JSON): o script do carrinho busca ao abrir a página e salva a cada mudança. */
@RestController
public class CarrinhoContaController {

	private final CarrinhoContaService carrinho;
	private final ContaService conta;

	public CarrinhoContaController(CarrinhoContaService carrinho, ContaService conta) {
		this.carrinho = carrinho;
		this.conta = conta;
	}

	@GetMapping("/minha-conta/carrinho")
	public ResponseEntity<List<CarrinhoContaService.Item>> obter(Principal principal) {
		return conta.buscarPorUsername(principal.getName())
				.map(u -> ResponseEntity.ok().header("Cache-Control", "no-store").body(carrinho.obter(u.getId())))
				.orElseGet(() -> ResponseEntity.status(403).build());
	}

	@PostMapping("/minha-conta/carrinho")
	public ResponseEntity<List<CarrinhoContaService.Item>> salvar(@RequestBody(required = false) List<CarrinhoContaService.Entrada> itens,
			Principal principal) {
		return conta.buscarPorUsername(principal.getName())
				.map(u -> ResponseEntity.ok().header("Cache-Control", "no-store").body(carrinho.salvar(u.getId(), itens)))
				.orElseGet(() -> ResponseEntity.status(403).build());
	}
}
