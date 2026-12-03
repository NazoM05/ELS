package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.example.nazomocambique.model.FormaPagamento;

/** Dados do pedido já extraídos para a nota (Java puro: não depende do banco, então é fácil de testar). */
public record DadosNota(String referencia, OffsetDateTime emissao, String nome, String cpf, String telefone, String email,
		String cep, String logradouro, String numero, String complemento, String bairro, String municipio, String uf,
		List<Item> itens, BigDecimal frete, BigDecimal valorPago, BigDecimal cashbackUsado, FormaPagamento forma) {

	/** Uma linha da nota. "categoria" é o nome da constante de Categoria (pode ser null: produto apagado). */
	public record Item(String codigo, String descricao, String categoria, int quantidade, BigDecimal valorUnitario) {
		BigDecimal total() {
			return valorUnitario.multiply(BigDecimal.valueOf(quantidade));
		}
	}
}
