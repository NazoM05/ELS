package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.ItemPedido;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.repository.PedidoRepository;

/**
 * Exportação de pedidos em CSV para o admin abrir no Excel ou no Google Planilhas: separador ";" e vírgula decimal
 * (padrão brasileiro), UTF-8 com BOM para os acentos aparecerem certos. Leva só o necessário para conferir vendas:
 * nada de CPF, endereço completo, telefone ou dados de pagamento.
 */
@Service
public class RelatorioVendasService {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final PedidoRepository pedidoRepository;

	public RelatorioVendasService(PedidoRepository pedidoRepository) {
		this.pedidoRepository = pedidoRepository;
	}

	@Transactional(readOnly = true)
	public byte[] pedidosCsv(LocalDate de, LocalDate ate) {
		StringBuilder sb = new StringBuilder("﻿");
		sb.append("Pedido;Data;Situação;Cliente;Cidade;UF;Pagamento;Itens;Peças;Subtotal;Frete;Cupom;Desconto do cupom;Cashback usado;Total\r\n");
		List<Pedido> pedidos = pedidoRepository.findAllByOrderByCriadoEmDescIdDesc();
		for (Pedido p : pedidos) {
			if (p.getCriadoEm() != null) {
				LocalDate dia = p.getCriadoEm().toLocalDate();
				if ((de != null && dia.isBefore(de)) || (ate != null && dia.isAfter(ate))) {
					continue;
				}
			}
			List<ItemPedido> itens = p.getItens() == null ? List.of() : p.getItens();
			String descricaoItens = itens.stream()
					.map(i -> i.getQuantidade() + "x " + i.getNomeProduto() + (i.getTamanho() == null ? "" : " (" + i.getTamanho() + ")"))
					.collect(Collectors.joining(" | "));
			int pecas = itens.stream().mapToInt(ItemPedido::getQuantidade).sum();
			linha(sb, p.getCodigo(), p.getCriadoEm() == null ? "" : DATA.format(p.getCriadoEm()),
					p.getStatus() == null ? "" : p.getStatus().getRotulo(), p.getNomeDestinatario(), p.getCidade(), p.getUf(),
					p.getFormaPagamento() == null ? "" : p.getFormaPagamento().getRotulo(), descricaoItens,
					String.valueOf(pecas), valor(p.getSubtotal()), valor(p.getFrete()),
					p.getCupomCodigo(), valor(p.getDescontoCupom()), valor(p.getCashbackUsado()), valor(p.getTotal()));
		}
		return sb.toString().getBytes(StandardCharsets.UTF_8);
	}

	private static String valor(BigDecimal v) {
		return v == null ? "" : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
	}

	private static void linha(StringBuilder sb, String... campos) {
		for (int i = 0; i < campos.length; i++) {
			if (i > 0) {
				sb.append(';');
			}
			sb.append(campo(campos[i]));
		}
		sb.append("\r\n");
	}

	/** Aspas quando precisa e proteção contra fórmula (=, +, -, @ no início viram texto no Excel). */
	static String campo(String v) {
		if (v == null) {
			return "";
		}
		String t = v.replace("\r", " ").replace("\n", " ");
		if (!t.isEmpty() && "=+-@\t".indexOf(t.charAt(0)) >= 0 && !t.matches("-?\\d+(,\\d+)?")) {
			t = "'" + t;
		}
		if (t.contains(";") || t.contains("\"")) {
			t = "\"" + t.replace("\"", "\"\"") + "\"";
		}
		return t;
	}
}
