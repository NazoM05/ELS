package com.example.nazomocambique.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;

/** Uma ação feita no painel (salvar produto, mudar configuração, aprovar avaliação...): quem, quando e o quê. */
@Entity
@Table(name = "registro_admin", indexes = @Index(name = "idx_registro_admin_quando", columnList = "quando"))
@Getter
@Setter
public class RegistroAdmin {

	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private LocalDateTime quando;

	@Column(nullable = false, length = 150)
	private String usuario;

	@Column(nullable = false, length = 120)
	private String acao;

	@Column(length = 300)
	private String detalhe;

	@Column(nullable = false, length = 200)
	private String caminho;

	@Column(nullable = false)
	private boolean sucesso;

	@Transient
	public String getQuandoFormatado() {
		return quando == null ? "" : FORMATO.format(quando);
	}
}
