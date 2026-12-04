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

	/** Título, frase de abertura e (opcional) orientação da etapa; vazio para etapas que não geram e-mail. */
	private record Etapa(String assunto, String titulo, String intro) {
	}

	private static Optional<Etapa> etapa(StatusPedido s, Pedido p) {
		String cod = p.getCodigo();
		return Optional.ofNullable(switch (s) {
			case AGUARDANDO_PAGAMENTO -> new Etapa("Recebemos seu pedido " + cod + " - " + LOJA, "Recebemos seu pedido",
					"Seu pedido foi registrado. Falta só o pagamento: abra a página do pedido para pagar"
							+ (p.getFormaPagamento() == null ? "" : " com " + p.getFormaPagamento().getRotulo()) + ".");
			case PAGO -> new Etapa("Pagamento confirmado - pedido " + cod + " - " + LOJA, "Pagamento confirmado",
					"Recebemos o seu pagamento. Já vamos separar os itens e avisamos quando o pedido for enviado.");
			case ENVIADO -> new Etapa("Seu pedido " + cod + " foi enviado - " + LOJA, "Seu pedido foi enviado",
					"Seu pedido saiu da loja e está a caminho.");
			case ENTREGUE -> new Etapa("Pedido " + cod + " entregue - " + LOJA, "Pedido entregue",
					"Marcamos o seu pedido como entregue. Esperamos que goste!");
			case CANCELADO -> new Etapa("Pedido " + cod + " cancelado - " + LOJA, "Pedido cancelado",
					"Seu pedido foi cancelado. Se houve pagamento, o estorno é feito pela mesma forma de pagamento.");
			default -> null;
		});
	}

	static boolean geraEmail(StatusPedido s) {
		return s == StatusPedido.AGUARDANDO_PAGAMENTO || s == StatusPedido.PAGO || s == StatusPedido.ENVIADO
				|| s == StatusPedido.ENTREGUE || s == StatusPedido.CANCELADO;
	}

	static Optional<MensagemEmail> montar(Pedido p, StatusPedido status, String destino, String urlBase) {
		Optional<Etapa> e = etapa(status, p);
		if (e.isEmpty() || destino == null || destino.isBlank()) return Optional.empty();
		String nome = primeiroNome(p);
		String link = urlBase == null || urlBase.isBlank() ? null : urlBase.replaceAll("/+$", "") + "/pedido/" + p.getId();
		String rastreio = status == StatusPedido.ENVIADO && p.getCodigoRastreio() != null && !p.getCodigoRastreio().isBlank()
				? p.getCodigoRastreio() : null;
		return Optional.of(new MensagemEmail(destino, e.get().assunto(), texto(p, e.get(), nome, link, rastreio),
				html(p, e.get(), nome, link, rastreio)));
	}

	private static String primeiroNome(Pedido p) {
		String n = p.getUsuario() == null ? null : p.getUsuario().getNome();
		if (n == null || n.isBlank()) n = p.getNomeDestinatario();
		return n == null || n.isBlank() ? null : n.trim().split("\\s+")[0];
	}

	private static String dinheiro(BigDecimal v) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(v == null ? BigDecimal.ZERO : v);
	}

	private static String texto(Pedido p, Etapa e, String nome, String link, String rastreio) {
		StringBuilder sb = new StringBuilder();
		sb.append(nome == null ? "Olá," : "Olá, " + nome + ",").append("\n\n").append(e.intro()).append("\n\n");
		sb.append("Pedido: ").append(p.getCodigo()).append("\n");
		if (rastreio != null) sb.append("Código de rastreio: ").append(rastreio).append("\n");
		sb.append("\nItens:\n");
		for (ItemPedido i : p.getItens()) {
			sb.append("- ").append(i.getQuantidade()).append("x ").append(i.getNomeProduto())
					.append(i.getTamanho() == null || i.getTamanho().isBlank() ? "" : " (" + i.getTamanho() + ")")
					.append(" - ").append(dinheiro(i.getTotal())).append("\n");
		}
		sb.append("\nFrete: ").append(dinheiro(p.getFrete())).append("\nTotal: ").append(dinheiro(p.getTotal())).append("\n");
		if (link != null) sb.append("\nVer o pedido: ").append(link).append("\n");
		sb.append("\nDúvidas? Responda este e-mail.\n\n").append(LOJA);
		return sb.toString();
	}

	private static String esc(String s) {
		return HtmlUtils.htmlEscape(s == null ? "" : s, "UTF-8");
	}

	private static String html(Pedido p, Etapa e, String nome, String link, String rastreio) {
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
				<tr><td style="padding:16px 24px 24px 24px;font-size:12px;line-height:1.5;color:#888888;border-top:1px solid #eeeeee;">
				Dúvidas? Responda este e-mail. %s
				</td></tr>
				</table>
				</td></tr>
				</table>
				</body>
				</html>
				""".formatted(LOJA, esc(e.titulo()), esc(nome == null ? "Olá," : "Olá, " + nome + ","), esc(e.intro()),
				esc(p.getCodigo()), blocoRastreio, linhas, esc(dinheiro(p.getFrete())), esc(dinheiro(p.getTotal())), botao, LOJA);
	}
}
