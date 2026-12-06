package com.example.nazomocambique.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * Avaliação de um produto por quem comprou e recebeu (pedido ENTREGUE). Uma por cliente e produto. Só aparece na loja
 * depois de aprovada pelo admin (Admin › Avaliações).
 */
@Entity
@Table(name = "avaliacao", uniqueConstraints = @UniqueConstraint(name = "uk_avaliacao_produto_usuario",
		columnNames = { "produto_id", "usuario_id" }))
@Getter
@Setter
public class Avaliacao {

	public enum Situacao { PENDENTE, APROVADA, RECUSADA }

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "produto_id", nullable = false)
	private Long produtoId;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	/** Primeiro nome do cliente, guardado na hora (o nome completo nunca aparece na loja). */
	@Column(name = "nome_exibicao", nullable = false, length = 40)
	private String nomeExibicao;

	@Column(nullable = false)
	private int nota;

	@Column(length = 600)
	private String comentario;

	@jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
	@Column(nullable = false, length = 12)
	private Situacao situacao = Situacao.PENDENTE;

	@Column(name = "criado_em", nullable = false)
	private LocalDateTime criadoEm;

	@Transient
	public String getData() {
		return criadoEm == null ? "" : DATA.format(criadoEm);
	}

	@Transient
	public String getEstrelas() {
		return "★".repeat(Math.max(0, Math.min(5, nota))) + "☆".repeat(Math.max(0, 5 - Math.min(5, nota)));
	}
}
