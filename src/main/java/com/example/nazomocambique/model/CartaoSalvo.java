package com.example.nazomocambique.model;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Cartão de crédito guardado na carteira do cliente. NUNCA guarda número completo nem CVV: o Asaas devolve um token
 * (tokenização) e a loja só grava o token, a bandeira, os 4 últimos dígitos, o nome impresso e a validade (para avisar
 * quando o cartão vence). O token só funciona para cobranças do cliente Asaas da própria conta.
 */
@Entity
@Table(name = "cartao_salvo", indexes = @Index(name = "idx_cartao_salvo_usuario", columnList = "usuario_id"),
		uniqueConstraints = @jakarta.persistence.UniqueConstraint(name = "uk_cartao_salvo_usuario_token_cartao",
				columnNames = { "usuario_id", "asaas_token", "final_cartao", "mes_validade", "ano_validade" }))
public class CartaoSalvo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	private Usuario usuario;

	@Column(name = "asaas_token", nullable = false, length = 100)
	private String asaasToken;

	@Column(nullable = false, length = 30)
	private String bandeira;

	@Column(name = "final_cartao", nullable = false, length = 4)
	private String finalCartao;

	@Column(name = "nome_titular", nullable = false, length = 60)
	private String nomeTitular;

	@Column(name = "mes_validade", nullable = false, length = 2)
	private String mesValidade;

	@Column(name = "ano_validade", nullable = false, length = 4)
	private String anoValidade;

	/** Cartão pré-selecionado no checkout. No máximo um por cliente (o serviço garante). */
	@Column(nullable = false)
	private boolean padrao;

	@Column(name = "criado_em", nullable = false)
	private LocalDateTime criadoEm = LocalDateTime.now();

	protected CartaoSalvo() {
	}

	public CartaoSalvo(Usuario usuario, String asaasToken, String bandeira, String finalCartao, String nomeTitular,
			String mesValidade, String anoValidade, boolean padrao) {
		this.usuario = usuario;
		this.asaasToken = asaasToken;
		this.bandeira = bandeira;
		this.finalCartao = finalCartao;
		this.nomeTitular = nomeTitular;
		this.mesValidade = mesValidade;
		this.anoValidade = anoValidade;
		this.padrao = padrao;
	}

	public Long getId() { return id; }
	public Usuario getUsuario() { return usuario; }
	public String getAsaasToken() { return asaasToken; }
	public String getBandeira() { return bandeira; }
	public String getFinalCartao() { return finalCartao; }
	public String getNomeTitular() { return nomeTitular; }
	public String getMesValidade() { return mesValidade; }
	public String getAnoValidade() { return anoValidade; }
	public boolean isPadrao() { return padrao; }
	public void setPadrao(boolean padrao) { this.padrao = padrao; }
	public LocalDateTime getCriadoEm() { return criadoEm; }

	/** "MM/AA", como aparece no cartão. */
	public String getValidadeTexto() {
		String ano = anoValidade == null || anoValidade.length() < 2 ? "" : anoValidade.substring(anoValidade.length() - 2);
		return mesValidade + "/" + ano;
	}

	/** O cartão vale até o último dia do mês de validade. */
	public boolean isVencido() {
		try {
			return YearMonth.of(Integer.parseInt(anoValidade), Integer.parseInt(mesValidade))
					.isBefore(YearMonth.now(ZoneId.of("America/Sao_Paulo")));
		} catch (RuntimeException e) {
			return true; // dado estranho: trata como vencido em vez de tentar cobrar
		}
	}

	/** Nunca mostra o token (evita vazar em log). */
	@Override
	public String toString() {
		return "CartaoSalvo[id=" + id + ", " + bandeira + " final " + finalCartao + "]";
	}
}
