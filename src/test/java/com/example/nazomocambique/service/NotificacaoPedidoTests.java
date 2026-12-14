package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.model.ConfiguracaoEmail;
import com.example.nazomocambique.model.FormaPagamento;
import com.example.nazomocambique.model.ItemPedido;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;

/** E-mails de pedido: chave desligada por padrão, uma chave por tipo de aviso e conteúdo seguro (texto escapado). */
class NotificacaoPedidoTests {

	private static Pedido pedido(String nome, String produto) {
		Usuario u = new Usuario();
		u.setUsername("cliente@teste.com");
		u.setEmail("cliente@teste.com");
		u.setNome(nome);
		Pedido p = new Pedido();
		p.setId(7L);
		p.setCodigo("NM-ABC123");
		p.setUsuario(u);
		p.setFormaPagamento(FormaPagamento.PIX);
		p.setFrete(new BigDecimal("12.50"));
		p.setTotal(new BigDecimal("112.50"));
		ItemPedido i = new ItemPedido();
		i.setNomeProduto(produto);
		i.setTamanho("M");
		i.setQuantidade(2);
		i.setPrecoUnitario(new BigDecimal("50.00"));
		p.adicionarItem(i);
		return p;
	}

	// ---------------------------------------------------------------- chave

	@Test
	void comecaLigadaMasSoNasEtapasQueGeramAviso() {
		ConfiguracaoEmail c = new ConfiguracaoEmail();
		assertTrue(c.isAtivo());
		assertTrue(c.enviaPara(StatusPedido.PAGO));
		assertFalse(c.enviaPara(StatusPedido.EM_SEPARACAO));
		c.setAtivo(false);
		for (StatusPedido s : StatusPedido.values()) assertFalse(c.enviaPara(s), s.name());
	}

	@Test
	void ligadaEnviaSoNasEtapasQueGeramAviso() {
		ConfiguracaoEmail c = new ConfiguracaoEmail();
		c.setAtivo(true);
		assertTrue(c.enviaPara(StatusPedido.AGUARDANDO_PAGAMENTO));
		assertTrue(c.enviaPara(StatusPedido.PAGO));
		assertTrue(c.enviaPara(StatusPedido.ENVIADO));
		assertTrue(c.enviaPara(StatusPedido.ENTREGUE));
		assertTrue(c.enviaPara(StatusPedido.CANCELADO));
		assertFalse(c.enviaPara(StatusPedido.EM_SEPARACAO), "etapa interna da equipe");
		assertFalse(c.enviaPara(StatusPedido.SEPARADO), "etapa interna da equipe");
		assertFalse(c.enviaPara(null));
	}

	@Test
	void cadaAvisoPodeSerDesligadoSeparadamente() {
		ConfiguracaoEmail c = new ConfiguracaoEmail();
		c.setAtivo(true);
		c.setPedidoEnviado(false);
		assertFalse(c.enviaPara(StatusPedido.ENVIADO));
		assertTrue(c.enviaPara(StatusPedido.PAGO));
	}

	// ---------------------------------------------------------------- conteúdo

	@Test
	void pedidoEnviadoTrazRastreioItensETotal() {
		Pedido p = pedido("Maria da Silva", "Camiseta Vice City");
		p.setCodigoRastreio("AB123456789BR");
		Optional<MensagemEmail> m = EmailPedidoTemplate.montar(p, StatusPedido.ENVIADO, "cliente@teste.com", "https://loja.exemplo/");

		assertTrue(m.isPresent());
		assertEquals("cliente@teste.com", m.get().para());
		assertTrue(m.get().assunto().contains("NM-ABC123"));
		for (String corpo : new String[] { m.get().texto(), m.get().html() }) {
			assertTrue(corpo.contains("AB123456789BR"), "rastreio");
			assertTrue(corpo.contains("Camiseta Vice City"), "item");
			assertTrue(corpo.contains("Olá, Maria"), "primeiro nome");
			assertFalse(corpo.contains("da Silva"));
		}
		assertTrue(m.get().html().contains("https://loja.exemplo/pedido/7"), "link sem barra dupla");
	}

	@Test
	void rastreioSoApareceNoAvisoDeEnvio() {
		Pedido p = pedido("Maria", "Camiseta");
		p.setCodigoRastreio("AB123456789BR");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.PAGO, "cliente@teste.com", "").orElseThrow();
		assertFalse(m.texto().contains("AB123456789BR"));
		assertFalse(m.html().contains("VER O PEDIDO"), "sem endereço público configurado não há botão");
	}

	@Test
	void etapasInternasNaoGeramMensagem() {
		Pedido p = pedido("Maria", "Camiseta");
		assertTrue(EmailPedidoTemplate.montar(p, StatusPedido.EM_SEPARACAO, "cliente@teste.com", "").isEmpty());
		assertTrue(EmailPedidoTemplate.montar(p, StatusPedido.SEPARADO, "cliente@teste.com", "").isEmpty());
	}

	@Test
	void semDestinoNaoMontaMensagem() {
		Pedido p = pedido("Maria", "Camiseta");
		assertTrue(EmailPedidoTemplate.montar(p, StatusPedido.PAGO, " ", "").isEmpty());
		assertTrue(EmailPedidoTemplate.montar(p, StatusPedido.PAGO, null, "").isEmpty());
	}

	@Test
	void nomeEProdutoComHtmlNaoViramTagNoEmail() {
		Pedido p = pedido("<script>x</script>", "<img src=x onerror=alert(1)>");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.CANCELADO, "cliente@teste.com", "").orElseThrow();
		assertFalse(m.html().contains("<script>"));
		assertFalse(m.html().contains("<img src=x"));
	}

	@Test
	void cancelamentoDeBoletoLevaOLinkDoReembolso() {
		Pedido p = pedido("Ana", "Camiseta");
		p.setEstornoLinkBoleto("https://sandbox.asaas.com/solicitar-estorno/abc");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.CANCELADO, "cliente@teste.com", "").orElseThrow();
		assertTrue(m.texto().contains("https://sandbox.asaas.com/solicitar-estorno/abc"));
		assertTrue(m.texto().contains("conta bancária"));
	}

	@Test
	void cadaEtapaTemAssuntoPropriaEMarcaDaLoja() {
		Pedido p = pedido("Maria", "Camiseta");
		for (StatusPedido s : new StatusPedido[] { StatusPedido.AGUARDANDO_PAGAMENTO, StatusPedido.PAGO, StatusPedido.ENVIADO,
				StatusPedido.ENTREGUE, StatusPedido.CANCELADO }) {
			MensagemEmail m = EmailPedidoTemplate.montar(p, s, "cliente@teste.com", "").orElseThrow();
			assertTrue(m.assunto().endsWith("Estilo London Store"), s.name());
		}
	}

	// ---------------------------------------------------------------- compra confirmada e DANFE simplificada

	private static final String CHAVE = "35261112345678000199550010000001231000001230";

	@Test
	void compraConfirmadaAgradeceEListaOsItens() {
		Pedido p = pedido("Maria da Silva", "Camiseta Vice City");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.PAGO, "cliente@teste.com", "").orElseThrow();
		assertTrue(m.assunto().startsWith("Compra confirmada"));
		for (String corpo : new String[] { m.texto(), m.html() }) {
			assertTrue(corpo.contains("Obrigado pela sua compra") || corpo.contains("agradecemos"), "agradecimento");
			assertTrue(corpo.contains("Camiseta Vice City"), "item comprado");
		}
	}

	@Test
	void danfeSimplificadaSemNotaAvisaQueAindaEstaSendoEmitidaESemInventarNumero() {
		Pedido p = pedido("Maria", "Camiseta");
		var danfe = EmailPedidoTemplate.DanfeResumo.semNota(true, false, "12345678000199");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.PAGO, "cliente@teste.com", "", danfe).orElseThrow();
		assertTrue(m.html().contains("DANFE SIMPLIFICADA"));
		assertTrue(m.html().contains("12.345.678/0001-99"), "CNPJ formatado");
		assertTrue(m.html().contains("ainda está sendo emitida"));
		assertFalse(m.html().contains("Chave de acesso"));
		assertTrue(m.texto().contains("ainda está sendo emitida"));
	}

	@Test
	void danfeSimplificadaComNotaAutorizadaMostraNumeroChaveELink() {
		Pedido p = pedido("Maria", "Camiseta");
		var danfe = new EmailPedidoTemplate.DanfeResumo(true, false, false, "12345678000199", true, "123", "1", CHAVE,
				"https://provedor.exemplo/danfe.pdf", "05/12/2026 às 21:00");
		MensagemEmail m = EmailPedidoTemplate.montarNota(p, "cliente@teste.com", "", danfe).orElseThrow();
		assertTrue(m.assunto().startsWith("Sua nota fiscal"));
		assertTrue(m.html().contains("NF-e nº 123"));
		assertTrue(m.html().contains("3526 1112 3456 7800 0199 5500 1000 0001 2310 0000 1230"), "chave em grupos de 4");
		assertTrue(m.html().contains("https://provedor.exemplo/danfe.pdf"));
		assertTrue(m.texto().contains("Chave de acesso: 3526 1112"));
		assertFalse(m.html().contains("ainda está sendo emitida"));
	}

	@Test
	void semIntegracaoFiscalVirajSoResumoDaCompraENaoPrometeNota() {
		Pedido p = pedido("Maria", "Camiseta");
		var danfe = EmailPedidoTemplate.DanfeResumo.semNota(false, true, "");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.PAGO, "cliente@teste.com", "", danfe).orElseThrow();
		assertTrue(m.html().contains("RESUMO DA COMPRA"));
		assertFalse(m.html().contains("DANFE"));
		assertFalse(m.html().contains("nota fiscal"));
	}

	@Test
	void danfeSoApareceNoEmailDeCompraConfirmada() {
		Pedido p = pedido("Maria", "Camiseta");
		var danfe = EmailPedidoTemplate.DanfeResumo.semNota(true, false, "12345678000199");
		assertFalse(EmailPedidoTemplate.montar(p, StatusPedido.ENVIADO, "cliente@teste.com", "", danfe).orElseThrow()
				.html().contains("DANFE SIMPLIFICADA"));
	}

	@Test
	void nomeComHtmlNaoViraTagNaDanfe() {
		Pedido p = pedido("<script>x</script>", "<b>Camiseta</b>");
		var danfe = EmailPedidoTemplate.DanfeResumo.semNota(true, false, "");
		MensagemEmail m = EmailPedidoTemplate.montar(p, StatusPedido.PAGO, "cliente@teste.com", "", danfe).orElseThrow();
		assertFalse(m.html().contains("<script>"));
		assertFalse(m.html().contains("<b>Camiseta"));
	}
}
