package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Optional;

import org.springframework.web.util.HtmlUtils;

import com.example.nazomocambique.model.ItemPedido;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;

/**
 * Texto dos e-mails de pedido (HTML e texto simples). E-mail não carrega o site.css, por isso o estilo é inline
 * (mesmo visual do e-mail de recuperação de senha). Todo texto vindo de cliente ou produto é escapado.
 */
final class EmailPedidoTemplate {

	static final String LOJA = "Estilo London Store";

	private EmailPedidoTemplate() {
	}

	/**
	 * O que a DANFE simplificada do e-mail precisa saber da nota. "fiscalLigado" = a loja emite NF-e; sem isso o bloco
	 * vira só "Resumo da compra" e não promete nota fiscal. Nunca inventa número nem chave: sem nota autorizada, avisa.
	 */
	record DanfeResumo(boolean fiscalLigado, boolean homologacao, boolean simulada, String cnpjEmitente, boolean autorizada,
			String numero, String serie, String chave, String urlDanfe, String autorizadaEm) {
		static DanfeResumo semNota(boolean fiscalLigado, boolean homologacao, String cnpjEmitente) {
			return new DanfeResumo(fiscalLigado, homologacao, false, cnpjEmitente, false, null, null, null, null, null);
		}
	}

	/** Título, frase de abertura e (opcional) orientação da etapa; vazio para etapas que não geram e-mail. */
	private record Etapa(String assunto, String titulo, String intro) {
	}

	private static Optional<Etapa> etapa(StatusPedido s, Pedido p) {
		String cod = p.getCodigo();
		return Optional.ofNullable(switch (s) {
			case AGUARDANDO_PAGAMENTO -> new Etapa("Recebemos seu pedido " + cod + " - " + LOJA, "Obrigado pela sua compra!",
					"Recebemos o seu pedido e agradecemos a confiança. Falta só o pagamento: abra a página do pedido para pagar"
							+ (p.getFormaPagamento() == null ? "" : " com " + p.getFormaPagamento().getRotulo()) + ".");
			case PAGO -> new Etapa("Compra confirmada - pedido " + cod + " - " + LOJA, "Obrigado pela sua compra!",
					"Recebemos o seu pagamento e a compra está confirmada. Já vamos separar os itens e avisamos quando o pedido for enviado.");
			case ENVIADO -> new Etapa("Seu pedido " + cod + " foi enviado - " + LOJA, "Seu pedido foi enviado",
					"Seu pedido saiu da loja e está a caminho.");
			case ENTREGUE -> new Etapa("Pedido " + cod + " entregue - " + LOJA, "Pedido entregue",
					"Marcamos o seu pedido como entregue. Esperamos que goste!");
			case CANCELADO -> new Etapa("Pedido " + cod + " cancelado - " + LOJA, "Pedido cancelado",
					p.getEstornoLinkBoleto() != null
							? "Seu pedido foi cancelado. Para receber o reembolso do boleto, informe a conta bancária de quem pagou neste link do Asaas: "
									+ p.getEstornoLinkBoleto()
							: "Seu pedido foi cancelado. Se houve pagamento, o estorno é feito pela mesma forma de pagamento.");
			default -> null;
		});
	}

	static Optional<MensagemEmail> montar(Pedido p, StatusPedido status, String destino, String urlBase) {
		return montar(p, status, destino, urlBase, null);
	}

	/** E-mail "Sua nota fiscal": enviado quando a NF-e é autorizada, com a DANFE simplificada com número e chave. */
	static Optional<MensagemEmail> montarNota(Pedido p, String destino, String urlBase, DanfeResumo danfe) {
		if (destino == null || destino.isBlank()) return Optional.empty();
		Etapa e = new Etapa("Sua nota fiscal - pedido " + p.getCodigo() + " - " + LOJA, "Sua nota fiscal chegou",
				"A nota fiscal da sua compra foi autorizada. Abaixo está a DANFE simplificada; o documento completo pode ser aberto pelo link.");
		String nome = primeiroNome(p);
		String link = urlBase == null || urlBase.isBlank() ? null : urlBase.replaceAll("/+$", "") + "/pedido/" + p.getId();
		return Optional.of(new MensagemEmail(destino, e.assunto(), texto(p, e, nome, link, null, danfe),
				html(p, e, nome, link, null, danfe)));
	}

	static Optional<MensagemEmail> montar(Pedido p, StatusPedido status, String destino, String urlBase, DanfeResumo danfe) {
		Optional<Etapa> e = etapa(status, p);
		if (e.isEmpty() || destino == null || destino.isBlank()) return Optional.empty();
		String nome = primeiroNome(p);
		String link = urlBase == null || urlBase.isBlank() ? null : urlBase.replaceAll("/+$", "") + "/pedido/" + p.getId();
		String rastreio = status == StatusPedido.ENVIADO && p.getCodigoRastreio() != null && !p.getCodigoRastreio().isBlank()
				? p.getCodigoRastreio() : null;
		// DANFE simplificada só no e-mail de compra confirmada (pagamento), que é onde o cliente espera o resumo fiscal
		DanfeResumo bloco = status == StatusPedido.PAGO ? danfe : null;
		return Optional.of(new MensagemEmail(destino, e.get().assunto(), texto(p, e.get(), nome, link, rastreio, bloco),
				html(p, e.get(), nome, link, rastreio, bloco)));
	}

	private static String primeiroNome(Pedido p) {
		String n = p.getUsuario() == null ? null : p.getUsuario().getNome();
		if (n == null || n.isBlank()) n = p.getNomeDestinatario();
		return n == null || n.isBlank() ? null : n.trim().split("\\s+")[0];
	}

	private static String dinheiro(BigDecimal v) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(v == null ? BigDecimal.ZERO : v);
	}

	private static String texto(Pedido p, Etapa e, String nome, String link, String rastreio, DanfeResumo danfe) {
		StringBuilder sb = new StringBuilder();
		sb.append(nome == null ? "Olá," : "Olá, " + nome + ",").append("\n\n").append(e.titulo()).append("\n").append(e.intro()).append("\n\n");
		sb.append("Pedido: ").append(p.getCodigo()).append("\n");
		if (rastreio != null) sb.append("Código de rastreio: ").append(rastreio).append("\n");
		sb.append("\nItens:\n");
		for (ItemPedido i : p.getItens()) {
			sb.append("- ").append(i.getQuantidade()).append("x ").append(i.getNomeProduto())
					.append(i.getTamanho() == null || i.getTamanho().isBlank() ? "" : " (" + i.getTamanho() + ")")
					.append(" - ").append(dinheiro(i.getTotal())).append("\n");
		}
		sb.append("\nFrete: ").append(freteTexto(p)).append("\nTotal: ").append(dinheiro(p.getTotal())).append("\n");
		if (danfe != null) sb.append(danfeTexto(p, danfe));
		if (link != null) sb.append("\nVer o pedido: ").append(link).append("\n");
		sb.append("\nDúvidas? Responda este e-mail.\n\n").append(LOJA);
		return sb.toString();
	}

	private static String esc(String s) {
		return HtmlUtils.htmlEscape(s == null ? "" : s, "UTF-8");
	}

	private static String html(Pedido p, Etapa e, String nome, String link, String rastreio, DanfeResumo danfe) {
		StringBuilder linhas = new StringBuilder();
		for (ItemPedido i : p.getItens()) {
			linhas.append("<tr><td style=\"padding:8px 0;border-bottom:1px solid #eeeeee;font-size:14px;\">")
					.append(i.getQuantidade()).append("x ").append(esc(i.getNomeProduto()))
					.append(i.getTamanho() == null || i.getTamanho().isBlank() ? "" : " <span style=\"color:#888888;\">(" + esc(i.getTamanho()) + ")</span>")
					.append("</td><td align=\"right\" style=\"padding:8px 0;border-bottom:1px solid #eeeeee;font-size:14px;white-space:nowrap;\">")
					.append(esc(dinheiro(i.getTotal()))).append("</td></tr>");
		}
		String blocoRastreio = rastreio == null ? "" : "<p style=\"margin:16px 0 0 0;font-size:14px;\">Código de rastreio: "
				+ "<strong style=\"font-family:'Courier New',monospace;letter-spacing:2px;\">" + esc(rastreio) + "</strong></p>";
		String blocoDanfe = danfe == null ? "" : danfeHtml(p, danfe);
		String botao = link == null ? "" : "<tr><td align=\"center\" style=\"padding:8px 24px 24px 24px;\">"
				+ "<a href=\"" + esc(link) + "\" style=\"display:inline-block;background:#111111;color:#ffffff;text-decoration:none;"
				+ "padding:12px 28px;border-radius:6px;font-size:13px;font-weight:bold;letter-spacing:1px;\">VER O PEDIDO</a></td></tr>";
		return """
				<!DOCTYPE html>
				<html lang="pt-BR">
				<body style="margin:0;padding:0;background:#f3f1ee;">
				<table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f3f1ee;padding:24px 12px;">
				<tr><td align="center">
				<table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:12px;overflow:hidden;font-family:Arial,Helvetica,sans-serif;color:#222222;">
				<tr><td style="background:#111111;padding:20px 24px;text-align:center;color:#ffffff;font-size:18px;font-weight:bold;letter-spacing:1px;">%s</td></tr>
				<tr><td style="padding:28px 24px 8px 24px;font-size:16px;line-height:1.5;">
				<h1 style="margin:0 0 12px 0;font-size:22px;">%s</h1>
				<p style="margin:0 0 6px 0;font-weight:bold;">%s</p>
				<p style="margin:0;">%s</p>
				<p style="margin:16px 0 0 0;font-size:14px;color:#444444;">Pedido <strong>%s</strong></p>
				%s
				</td></tr>
				<tr><td style="padding:16px 24px;">
				<table role="presentation" width="100%%" cellpadding="0" cellspacing="0">%s
				<tr><td style="padding:8px 0;font-size:14px;color:#444444;">Frete</td><td align="right" style="padding:8px 0;font-size:14px;color:#444444;">%s</td></tr>
				<tr><td style="padding:8px 0;font-size:16px;font-weight:bold;">Total</td><td align="right" style="padding:8px 0;font-size:16px;font-weight:bold;">%s</td></tr>
				</table>
				</td></tr>
				%s
				%s
				<tr><td style="padding:16px 24px 24px 24px;font-size:12px;line-height:1.5;color:#888888;border-top:1px solid #eeeeee;">
				Dúvidas? Responda este e-mail. %s
				</td></tr>
				</table>
				</td></tr>
				</table>
				</body>
				</html>
				""".formatted(LOJA, esc(e.titulo()), esc(nome == null ? "Olá," : "Olá, " + nome + ","), esc(e.intro()),
				esc(p.getCodigo()), blocoRastreio, linhas, esc(freteTexto(p)), esc(dinheiro(p.getTotal())), blocoDanfe, botao, LOJA);
	}

	// ---------------------------------------------------------------- DANFE simplificada

	/** Chave de acesso em grupos de 4 dígitos (como aparece na DANFE). */
	static String chaveEmGrupos(String chave) {
		String c = chave == null ? "" : chave.replaceAll("\\s", "");
		return c.replaceAll("(.{4})(?=.)", "$1 ");
	}

	private static String cnpjFormatado(String cnpj) {
		String d = cnpj == null ? "" : cnpj.replaceAll("\\D", "");
		return d.length() == 14 ? d.replaceAll("(\\d{2})(\\d{3})(\\d{3})(\\d{4})(\\d{2})", "$1.$2.$3/$4-$5") : d;
	}

	/** Aviso sobre a situação da nota, sem inventar dado fiscal. */
	private static String avisoNota(DanfeResumo d) {
		if (!d.fiscalLigado()) return null;
		if (d.autorizada()) {
			if (d.simulada()) return "NOTA SIMULADA (projeto de curso): CNPJ, número e chave são fictícios e o documento não tem valor fiscal.";
			return d.homologacao() ? "Nota emitida em ambiente de testes: sem valor fiscal." : null;
		}
		return "A nota fiscal desta compra ainda está sendo emitida. Assim que for autorizada, você recebe outro e-mail com o número e a chave de acesso.";
	}

	private static String titulo(DanfeResumo d) {
		return d.fiscalLigado() ? "DANFE simplificada" : "Resumo da compra";
	}

	private static String danfeTexto(Pedido p, DanfeResumo d) {
		StringBuilder sb = new StringBuilder("\n----------------------------------------\n").append(titulo(d).toUpperCase()).append("\n");
		sb.append("Emitente: ").append(LOJA);
		if (!cnpjFormatado(d.cnpjEmitente()).isEmpty()) sb.append(" - CNPJ ").append(cnpjFormatado(d.cnpjEmitente()));
		sb.append("\nDestinatário: ").append(p.getNomeDestinatario() == null ? "" : p.getNomeDestinatario()).append("\n");
		if (d.fiscalLigado() && d.autorizada()) {
			sb.append("NF-e nº ").append(d.numero() == null ? "-" : d.numero()).append(" série ").append(d.serie() == null ? "-" : d.serie());
			if (d.autorizadaEm() != null) sb.append(" - autorizada em ").append(d.autorizadaEm());
			sb.append("\nChave de acesso: ").append(chaveEmGrupos(d.chave())).append("\n");
			if (d.urlDanfe() != null && d.urlDanfe().startsWith("http")) sb.append(d.simulada() ? "DANFE simulada: " : "DANFE oficial: ").append(d.urlDanfe()).append("\n");
		}
		String aviso = avisoNota(d);
		if (aviso != null) sb.append(aviso).append("\n");
		return sb.toString();
	}

	private static String danfeHtml(Pedido p, DanfeResumo d) {
		StringBuilder itens = new StringBuilder();
		int n = 1;
		for (ItemPedido i : p.getItens()) {
			itens.append("<tr><td style=\"padding:3px 4px;border-bottom:1px solid #dddddd;\">").append(n++)
					.append("</td><td style=\"padding:3px 4px;border-bottom:1px solid #dddddd;\">").append(esc(i.getNomeProduto()))
					.append(i.getTamanho() == null || i.getTamanho().isBlank() ? "" : " - Tam. " + esc(i.getTamanho()))
					.append("</td><td align=\"right\" style=\"padding:3px 4px;border-bottom:1px solid #dddddd;\">").append(i.getQuantidade())
					.append("</td><td align=\"right\" style=\"padding:3px 4px;border-bottom:1px solid #dddddd;white-space:nowrap;\">")
					.append(esc(dinheiro(i.getPrecoUnitario())))
					.append("</td><td align=\"right\" style=\"padding:3px 4px;border-bottom:1px solid #dddddd;white-space:nowrap;\">")
					.append(esc(dinheiro(i.getTotal()))).append("</td></tr>");
		}
		String cnpj = cnpjFormatado(d.cnpjEmitente());
		StringBuilder fiscal = new StringBuilder();
		if (d.fiscalLigado() && d.autorizada()) {
			fiscal.append("<p style=\"margin:8px 0 0 0;\"><strong>NF-e nº ").append(esc(d.numero() == null ? "-" : d.numero()))
					.append(" &middot; série ").append(esc(d.serie() == null ? "-" : d.serie())).append("</strong>")
					.append(d.autorizadaEm() == null ? "" : " &middot; autorizada em " + esc(d.autorizadaEm())).append("</p>")
					.append("<p style=\"margin:6px 0 0 0;\">Chave de acesso<br><span style=\"font-family:'Courier New',monospace;font-size:12px;word-break:break-all;\">")
					.append(esc(chaveEmGrupos(d.chave()))).append("</span></p>");
			if (d.urlDanfe() != null && d.urlDanfe().startsWith("http")) {
				fiscal.append("<p style=\"margin:10px 0 0 0;\"><a href=\"").append(esc(d.urlDanfe()))
						.append("\" style=\"color:#111111;font-weight:bold;\">" + (d.simulada() ? "Abrir a DANFE simulada" : "Abrir a DANFE oficial (PDF)") + "</a></p>");
			}
		}
		String aviso = avisoNota(d);
		if (aviso != null) {
			fiscal.append("<p style=\"margin:10px 0 0 0;color:#666666;font-size:12px;\">").append(esc(aviso)).append("</p>");
		}
		return "<tr><td style=\"padding:0 24px 16px 24px;\"><table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
				+ "style=\"border:1px solid #111111;font-size:12px;line-height:1.4;\"><tr><td style=\"padding:10px 12px;\">"
				+ "<p style=\"margin:0;font-size:13px;font-weight:bold;letter-spacing:1px;\">" + esc(titulo(d).toUpperCase()) + "</p>"
				+ "<p style=\"margin:6px 0 0 0;\"><strong>Emitente:</strong> " + esc(LOJA) + (cnpj.isEmpty() ? "" : " &middot; CNPJ " + esc(cnpj)) + "</p>"
				+ "<p style=\"margin:2px 0 0 0;\"><strong>Destinatário:</strong> " + esc(p.getNomeDestinatario()) + "</p>"
				+ "<p style=\"margin:2px 0 8px 0;\"><strong>Pedido:</strong> " + esc(p.getCodigo())
				+ (p.getFormaPagamento() == null ? "" : " &middot; <strong>Pagamento:</strong> " + esc(p.getFormaPagamento().getRotulo())) + "</p>"
				+ "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"font-size:12px;\">"
				+ "<tr style=\"background:#f3f1ee;\"><td style=\"padding:3px 4px;\">Item</td><td style=\"padding:3px 4px;\">Descrição</td>"
				+ "<td align=\"right\" style=\"padding:3px 4px;\">Qtd</td><td align=\"right\" style=\"padding:3px 4px;\">Unit.</td>"
				+ "<td align=\"right\" style=\"padding:3px 4px;\">Total</td></tr>" + itens + "</table>"
				+ "<p style=\"margin:8px 0 0 0;text-align:right;\">Frete: " + esc(freteTexto(p)) + " &middot; <strong>Total: "
				+ esc(dinheiro(p.getTotal())) + "</strong></p>" + fiscal + "</td></tr></table></td></tr>";
	}

	private static String freteTexto(Pedido p) {
		return p.isFreteACombinar() ? "A combinar (Uber Flash)" : dinheiro(p.getFrete());
	}
}
