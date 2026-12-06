package com.example.nazomocambique.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Carrinho de quem está logado, guardado no servidor para aparecer em qualquer aparelho. Guarda só produto, tamanho e
 * quantidade ("12:M:2;7:UNICO:1"); nome, preço e foto vêm sempre do cadastro atual na hora de mostrar.
 */
@Entity
@Table(name = "carrinho_salvo")
@Getter
@Setter
public class CarrinhoSalvo {

	@Id
	@Column(name = "usuario_id")
	private Long usuarioId;

	@Column(nullable = false, length = 4000)
	private String itens;

	@Column(name = "atualizado_em", nullable = false)
	private LocalDateTime atualizadoEm;
}
