package com.example.nazomocambique.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Cupom de desconto, normalmente ligado a um parceiro (influenciador, loja amiga, evento). O desconto vale só sobre
 * os produtos, nunca sobre o frete. Usos = pedidos não cancelados que levaram o código.
 */
@Entity
@Table(name = "cupom")
@Getter
@Setter
public class Cupom {

	public static final String PERCENTUAL = "PERCENTUAL";
	public static final String VALOR = "VALOR";
	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Sempre em maiúsculas: A–Z, 0–9, "-" e "_", de 3 a 30 caracteres. */
	@Column(length = 30, nullable = false, unique = true)
	private String codigo;

	/** Quem divulga o cupom (para o relatório de parcerias). */
	@Column(length = 80)
	private String parceiro;

	@Column(length = 200)
	private String descricao;

	@Column(length = 12, nullable = false)
	private String tipo = PERCENTUAL;

	/** Percentual (1 a 90) ou valor em reais, conforme o tipo. */
	@Column(precision = 10, scale = 2, nullable = false)
	private BigDecimal valor;

	/** Subtotal mínimo dos produtos para o cupom valer; null = sem mínimo. */
	@Column(precision = 10, scale = 2)
	private BigDecimal minimoPedido;

	private LocalDate validoDe;

	private LocalDate validoAte;

	/** Total de usos permitidos; null = sem limite. */
	private Integer limiteUsos;

	/** Usos por cliente; null = sem limite. */
	private Integer limitePorCliente;

	/** Comissão do parceiro sobre as vendas pagas com o cupom (só para o relatório). */
	@Column(precision = 5, scale = 2)
	private BigDecimal comissaoPercentual;

	private boolean ativo = true;

	private LocalDateTime criadoEm;

	@PrePersist
	void aoCriar() {
		if (criadoEm == null) criadoEm = LocalDateTime.now();
	}

	public boolean isPercentual() {
		return PERCENTUAL.equals(tipo);
	}

	/** Desconto sobre o subtotal dos produtos, nunca maior que ele. */
	public BigDecimal descontoPara(BigDecimal subtotal) {
		if (subtotal == null || subtotal.signum() <= 0 || valor == null) return BigDecimal.ZERO.setScale(2);
		BigDecimal d = isPercentual()
				? subtotal.multiply(valor).divide(BigDecimal.valueOf(100), 2, RoundingMode.DOWN)
				: valor.setScale(2, RoundingMode.HALF_UP);
		return d.min(subtotal).setScale(2, RoundingMode.HALF_UP);
	}

	public String getValorFormatado() {
		if (valor == null) return "";
		return isPercentual() ? valor.stripTrailingZeros().toPlainString() + "%"
				: "R$ " + String.format(java.util.Locale.forLanguageTag("pt-BR"), "%,.2f", valor);
	}

	public String getValidadeFormatada() {
		if (validoDe == null && validoAte == null) return "Sem prazo";
		if (validoDe == null) return "Até " + validoAte.format(DATA);
		if (validoAte == null) return "A partir de " + validoDe.format(DATA);
		return validoDe.format(DATA) + " a " + validoAte.format(DATA);
	}

	public boolean isVencido() {
		return validoAte != null && LocalDate.now().isAfter(validoAte);
	}
}
