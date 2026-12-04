package com.example.nazomocambique.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * Endereço salvo pelo cliente (o cliente pode ter vários). Cada etiqueta (Casa, Trabalho) pertence a no máximo um
 * endereço da conta, e só um endereço é o padrão. O padrão é copiado para os campos de endereço do {@link Usuario},
 * que são os que o checkout, a carteira e o Asaas já usam: assim o checkout já abre com o endereço padrão.
 */
@Entity
@Table(name = "endereco_usuario", indexes = @Index(name = "idx_endereco_usuario_usuario", columnList = "usuario_id"))
public class EnderecoUsuario {

	/** Etiquetas disponíveis (valor gravado -> rótulo na tela). */
	public static final java.util.Map<String, String> TAGS = java.util.Map.of("CASA", "Casa", "TRABALHO", "Trabalho");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	/** CASA, TRABALHO ou null (sem etiqueta). */
	@Column(length = 20)
	private String tag;

	@Column(length = 9)
	private String cep;

	@Column(length = 150)
	private String endereco;

	@Column(length = 20)
	private String numero;

	@Column(length = 60)
	private String complemento;

	@Column(length = 80)
	private String bairro;

	@Column(length = 80)
	private String cidade;

	@Column(length = 2)
	private String uf;

	@Column(nullable = false)
	private boolean padrao;

	private LocalDateTime criadoEm;

	public Long getId() {
		return id;
	}

	public Long getUsuarioId() {
		return usuarioId;
	}

	public void setUsuarioId(Long usuarioId) {
		this.usuarioId = usuarioId;
	}

	public String getTag() {
		return tag;
	}

	public void setTag(String tag) {
		this.tag = tag;
	}

	/** "Casa", "Trabalho" ou null. */
	@Transient
	public String getRotuloTag() {
		return tag == null ? null : TAGS.get(tag);
	}

	public String getCep() {
		return cep;
	}

	public void setCep(String cep) {
		this.cep = cep;
	}

	@Transient
	public String getCepFormatado() {
		return cep != null && cep.length() == 8 ? cep.substring(0, 5) + "-" + cep.substring(5) : cep;
	}

	public String getEndereco() {
		return endereco;
	}

	public void setEndereco(String endereco) {
		this.endereco = endereco;
	}

	public String getNumero() {
		return numero;
	}

	public void setNumero(String numero) {
		this.numero = numero;
	}

	public String getComplemento() {
		return complemento;
	}

	public void setComplemento(String complemento) {
		this.complemento = complemento;
	}

	public String getBairro() {
		return bairro;
	}

	public void setBairro(String bairro) {
		this.bairro = bairro;
	}

	public String getCidade() {
		return cidade;
	}

	public void setCidade(String cidade) {
		this.cidade = cidade;
	}

	public String getUf() {
		return uf;
	}

	public void setUf(String uf) {
		this.uf = uf;
	}

	public boolean isPadrao() {
		return padrao;
	}

	public void setPadrao(boolean padrao) {
		this.padrao = padrao;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

	public void setCriadoEm(LocalDateTime criadoEm) {
		this.criadoEm = criadoEm;
	}

	/** "Rua X, 100 - Apto 2" */
	@Transient
	public String getLinha1() {
		StringBuilder sb = new StringBuilder(endereco == null ? "" : endereco);
		if (numero != null && !numero.isBlank()) {
			sb.append(", ").append(numero);
		}
		if (complemento != null && !complemento.isBlank()) {
			sb.append(" - ").append(complemento);
		}
		return sb.toString();
	}

	/** "Centro · Porto Alegre/RS · CEP 90010-000" */
	@Transient
	public String getLinha2() {
		StringBuilder sb = new StringBuilder();
		if (bairro != null && !bairro.isBlank()) {
			sb.append(bairro).append(" · ");
		}
		sb.append(cidade == null ? "" : cidade);
		if (uf != null && !uf.isBlank()) {
			sb.append('/').append(uf);
		}
		if (cep != null && !cep.isBlank()) {
			sb.append(" · CEP ").append(getCepFormatado());
		}
		return sb.toString();
	}
}
