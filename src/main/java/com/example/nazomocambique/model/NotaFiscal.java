package com.example.nazomocambique.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;

/**
 * Nota fiscal eletrônica (NF-e, modelo 55) de um pedido. Uma por pedido (restrição única). Número, série, chave,
 * DANFE e XML vêm sempre da resposta do provedor fiscal: nada disso é inventado pela loja.
 */
@Entity
@Getter
@Setter
public class NotaFiscal {

	private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "pedido_id", nullable = false, unique = true)
	private Pedido pedido;

	/** Identificador do documento no provedor (ex.: NF-EL-261120-7K3Q). Único e estável: serve para consultar de novo. */
	@Column(nullable = false, unique = true, updatable = false, length = 40)
	private String referencia;

	@Enumerated(EnumType.STRING)
	@Column(length = 20, nullable = false)
	private StatusNotaFiscal status = StatusNotaFiscal.PENDENTE;

	@Column(length = 20)
	private String numero;

	@Column(length = 10)
	private String serie;

	@Column(length = 60)
	private String chaveAcesso;

	@Column(length = 500)
	private String urlDanfe;

	@Column(length = 500)
	private String urlXml;

	/** Última mensagem da SEFAZ/provedor (motivo da rejeição, por exemplo). */
	@Column(length = 500)
	private String mensagem;

	@Column(length = 255)
	private String justificativaCancelamento;

	private LocalDateTime criadoEm;
	private LocalDateTime atualizadoEm;
	private LocalDateTime autorizadaEm;
	private LocalDateTime canceladaEm;

	@PrePersist
	void aoCriar() {
		this.criadoEm = LocalDateTime.now();
		this.atualizadoEm = this.criadoEm;
	}

	@PreUpdate
	void aoAtualizar() {
		this.atualizadoEm = LocalDateTime.now();
	}

	@Transient
	public boolean isAutorizada() {
		return status == StatusNotaFiscal.AUTORIZADA;
	}

	@Transient
	public String getAutorizadaEmFormatado() {
		return autorizadaEm == null ? null : autorizadaEm.format(FORMATO_DATA);
	}

	@Transient
	public String getCanceladaEmFormatado() {
		return canceladaEm == null ? null : canceladaEm.format(FORMATO_DATA);
	}
}
