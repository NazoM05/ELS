package com.example.nazomocambique.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Transient;

@Entity
@Inheritance(strategy = InheritanceType.JOINED)
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true)
	private String username;

	@Column(length = 150)
	private String email;

	private String senha; // hash BCrypt, quando existir login

	private String role; // "ROLE_ADMIN", "ROLE_SEPARADOR" (só a separação de pedidos), "ROLE_USUARIO"

	private String nome;

	// Dados pessoais (tela de perfil). CPF guardado só com os 11 dígitos; um CPF por conta.
	@Column(unique = true, length = 11)
	private String cpf;

	private LocalDate dataNascimento;

	// Endereço padrão salvo no checkout para reutilização nas próximas compras.
	@Column(length = 80)
	private String telefone;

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

	@Column(length = 40)
	private String servicoFretePreferido;

	@Column(nullable = false)
	private boolean ativo = true;

	/** Momento em que a conta foi encerrada pelo próprio titular. */
	private LocalDateTime dataInativacao;

	/** Momento em que os dados pessoais dispensáveis foram anonimizados após o encerramento. */
	private LocalDateTime dadosAnonimizadosEm;

	public LocalDateTime getDadosAnonimizadosEm() { return dadosAnonimizadosEm; }
	public void setDadosAnonimizadosEm(LocalDateTime dadosAnonimizadosEm) { this.dadosAnonimizadosEm = dadosAnonimizadosEm; }

	/** Diferencia encerramento voluntário de bloqueio administrativo. */
	// default no banco: o Hibernate (ddl-auto=update) não consegue criar coluna NOT NULL sem default numa tabela com dados
	@Column(nullable = false, columnDefinition = "boolean default false not null")
	private boolean encerramentoSolicitadoPeloUsuario = false;

	/** Quando a pessoa aceitou os Termos e Condições e a Política de Privacidade (null em contas antigas). */
	private LocalDateTime termosAceitosEm;

	public LocalDateTime getDataInativacao() { return dataInativacao; }
	public void setDataInativacao(LocalDateTime dataInativacao) { this.dataInativacao = dataInativacao; }
	public boolean isEncerramentoSolicitadoPeloUsuario() { return encerramentoSolicitadoPeloUsuario; }
	public void setEncerramentoSolicitadoPeloUsuario(boolean encerramentoSolicitadoPeloUsuario) { this.encerramentoSolicitadoPeloUsuario = encerramentoSolicitadoPeloUsuario; }

	public LocalDateTime getTermosAceitosEm() {
		return termosAceitosEm;
	}

	public void setTermosAceitosEm(LocalDateTime termosAceitosEm) {
		this.termosAceitosEm = termosAceitosEm;
	}

	public void setId(Long id) {
		this.id =id;
	}
	
	public Long getId() {
		return id;
	}
	
	public String getUsername() {
		return username;
	}
	
	public void setUsername(String username) {
		this.username = username;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}
	
	public String getSenha() {
		return senha;
	}
	
	public void setSenha(String senha) {
		this.senha = senha;
	}
	
	public String getRole() {
		return role;
	}
	
	public void setRole(String role) {
		this.role = role;
	}
	
	public String getNome() {
		return nome;
	}
	
	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getCpf() {
		return cpf;
	}

	public void setCpf(String cpf) {
		this.cpf = cpf;
	}

	public LocalDate getDataNascimento() {
		return dataNascimento;
	}

	public void setDataNascimento(LocalDate dataNascimento) {
		this.dataNascimento = dataNascimento;
	}

	/** CPF no formato 000.000.000-00; null quando não informado. */
	@Transient
	public String getCpfFormatado() {
		if (cpf == null || cpf.length() != 11) {
			return cpf;
		}
		return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
	}

	/** Telefone no formato (51) 99999-9999 ou (51) 9999-9999; o valor guardado se não tiver 10 ou 11 números. */
	@Transient
	public String getTelefoneFormatado() {
		if (telefone == null || (telefone.length() != 10 && telefone.length() != 11)) {
			return telefone;
		}
		int meio = telefone.length() == 11 ? 7 : 6;
		return "(" + telefone.substring(0, 2) + ") " + telefone.substring(2, meio) + "-" + telefone.substring(meio);
	}

	/** CEP no formato 00000-000; o valor guardado se não tiver 8 números. */
	@Transient
	public String getCepFormatado() {
		if (cep == null || cep.length() != 8) {
			return cep;
		}
		return cep.substring(0, 5) + "-" + cep.substring(5);
	}

	/** CPF com os dados parcialmente ocultos para exibição: ***.456.789-**; null quando não informado. */
	@Transient
	public String getCpfMascarado() {
		if (cpf == null || cpf.length() != 11) {
			return null;
		}
		return "***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**";
	}

	/** Nome para exibir nas telas do admin: o nome, ou o e-mail (login) quando a conta não tem nome. */
	@Transient
	public String getNomeExibicao() {
		return nome != null && !nome.isBlank() ? nome : username;
	}

	/** Perfil em português: Administrador, Separador ou Cliente. */
	@Transient
	public String getRotuloPerfil() {
		if ("ROLE_ADMIN".equals(role)) {
			return "Administrador";
		}
		if ("ROLE_SEPARADOR".equals(role)) {
			return "Separador";
		}
		return "Cliente";
	}

	/** Data de nascimento no formato dd/MM/yyyy; null quando não informada. */
	@Transient
	public String getDataNascimentoFormatada() {
		return dataNascimento == null ? null : dataNascimento.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
	}


	public String getTelefone() { return telefone; }
	public void setTelefone(String telefone) { this.telefone = telefone; }
	public String getCep() { return cep; }
	public void setCep(String cep) { this.cep = cep; }
	public String getEndereco() { return endereco; }
	public void setEndereco(String endereco) { this.endereco = endereco; }
	public String getNumero() { return numero; }
	public void setNumero(String numero) { this.numero = numero; }
	public String getComplemento() { return complemento; }
	public void setComplemento(String complemento) { this.complemento = complemento; }
	public String getBairro() { return bairro; }
	public void setBairro(String bairro) { this.bairro = bairro; }
	public String getCidade() { return cidade; }
	public void setCidade(String cidade) { this.cidade = cidade; }
	public String getUf() { return uf; }
	public void setUf(String uf) { this.uf = uf; }
	public String getServicoFretePreferido() { return servicoFretePreferido; }
	public void setServicoFretePreferido(String servicoFretePreferido) { this.servicoFretePreferido = servicoFretePreferido; }

	public boolean getAtivo() {
		return ativo;
	}
	
	public void setAtivo(boolean ativo) {
		this.ativo = ativo;
	}
}