package com.example.nazomocambique.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Pedido de troca, desistência (direito de arrependimento) ou defeito feito pelo cliente na tela do pedido.
 * Prazos contados da entrega, conforme a página Trocas e Devoluções: troca 30 dias, desistência 7, defeito 90.
 */
@Entity
@Table(name = "solicitacao_devolucao")
@Getter
@Setter
public class SolicitacaoDevolucao {

	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	public enum Tipo {
		TROCA("Troca de tamanho ou modelo", 30), ARREPENDIMENTO("Desistência da compra (direito de arrependimento)", 7),
		DEFEITO("Produto com defeito", 90);

		private final String rotulo;
		private final int prazoDias;

		Tipo(String rotulo, int prazoDias) {
			this.rotulo = rotulo;
			this.prazoDias = prazoDias;
		}

		public String getRotulo() {
			return rotulo;
		}

		public int getPrazoDias() {
			return prazoDias;
		}
	}

	public static final String ABERTA = "ABERTA";
	public static final String APROVADA = "APROVADA";
	public static final String RECUSADA = "RECUSADA";
	public static final String CONCLUIDA = "CONCLUIDA";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "pedido_id")
	private Pedido pedido;

	@Column(length = 20, nullable = false)
	private String tipo;

	@Column(length = 500, nullable = false)
	private String motivo;

	@Column(length = 20, nullable = false)
	private String status = ABERTA;

	@Column(length = 500)
	private String resposta;

	private LocalDateTime criadaEm;

	private LocalDateTime atualizadaEm;

	@PrePersist
	void aoCriar() {
		if (criadaEm == null) criadaEm = LocalDateTime.now();
		atualizadaEm = criadaEm;
	}

	public Tipo getTipoEnum() {
		try {
			return Tipo.valueOf(tipo);
		} catch (RuntimeException e) {
			return null;
		}
	}

	public String getTipoRotulo() {
		Tipo t = getTipoEnum();
		return t == null ? tipo : t.getRotulo();
	}

	public String getStatusRotulo() {
		return switch (status) {
			case ABERTA -> "Em análise";
			case APROVADA -> "Aprovada: aguarde as instruções de postagem";
			case RECUSADA -> "Recusada";
			case CONCLUIDA -> "Concluída";
			default -> status;
		};
	}

	public String getCriadaEmFormatado() {
		return criadaEm == null ? "" : criadaEm.format(FORMATO);
	}

	public boolean isAberta() {
		return ABERTA.equals(status) || APROVADA.equals(status);
	}
}
