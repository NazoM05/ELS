package com.example.nazomocambique.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Pedido de "Avise-me quando chegar": o e-mail recebe um aviso quando o tamanho esgotado volta ao estoque. Depois do
 * aviso a linha é apagada (só guardamos o e-mail enquanto ele serve para alguma coisa).
 */
@Entity
@Table(name = "aviso_estoque", indexes = @Index(name = "idx_aviso_estoque_produto", columnList = "produto_id, tamanho"))
@Getter
@Setter
public class AvisoEstoque {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "produto_id", nullable = false)
	private Long produtoId;

	@Column(nullable = false, length = 20)
	private String tamanho;

	@Column(nullable = false, length = 150)
	private String email;

	@Column(name = "criado_em", nullable = false)
	private LocalDateTime criadoEm;

	public AvisoEstoque() {
	}

	public AvisoEstoque(Long produtoId, String tamanho, String email) {
		this.produtoId = produtoId;
		this.tamanho = tamanho;
		this.email = email;
		this.criadoEm = LocalDateTime.now();
	}
}
