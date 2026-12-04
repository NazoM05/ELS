package com.example.nazomocambique.service;

import org.springframework.web.util.HtmlUtils;

/**
 * Texto do e-mail de recuperação de senha, em HTML e em texto simples (a versão simples vai junto para
 * leitores de e-mail que não mostram HTML). E-mail não carrega o site.css, por isso o estilo é inline.
 */
final class EmailRecuperacaoSenha {

    static final String ASSUNTO = "Seu código para redefinir a senha - Estilo London Store";
    private static final String LOJA = "Estilo London Store";

    private EmailRecuperacaoSenha() {
    }

    static String texto(String nome, String codigo, int validadeMinutos) {
        return saudacaoTexto(nome) + "\n\n"
                + "Recebemos um pedido para redefinir a senha da sua conta na " + LOJA + ".\n\n"
                + "Seu código de verificação: " + codigo + "\n\n"
                + "Digite o código na tela de redefinição de senha. Ele vale por " + validadeMinutos
                + " minutos e só pode ser usado uma vez.\n\n"
                + "Não pediu essa alteração? Ignore este e-mail: sua senha continua a mesma.\n"
                + "Por segurança, nunca compartilhe este código com ninguém. A nossa equipe não pede o código.\n\n"
                + LOJA;
    }

    static String html(String nome, String codigo, int validadeMinutos) {
        String cumprimento = HtmlUtils.htmlEscape(saudacaoTexto(nome), "UTF-8");
        String c = HtmlUtils.htmlEscape(codigo, "UTF-8");
        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <body style="margin:0;padding:0;background:#f3f1ee;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f3f1ee;padding:24px 12px;">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:480px;background:#ffffff;border-radius:12px;overflow:hidden;font-family:Arial,Helvetica,sans-serif;color:#222222;">
                <tr><td style="background:#111111;padding:20px 24px;text-align:center;color:#ffffff;font-size:18px;font-weight:bold;letter-spacing:1px;">%s</td></tr>
                <tr><td style="padding:28px 24px 8px 24px;font-size:16px;line-height:1.5;">
                <p style="margin:0 0 12px 0;font-weight:bold;">%s</p>
                <p style="margin:0 0 20px 0;">Recebemos um pedido para redefinir a senha da sua conta. Use o código abaixo na tela de redefinição:</p>
                </td></tr>
                <tr><td align="center" style="padding:0 24px;">
                <div style="display:inline-block;background:#f3f1ee;border:1px dashed #999999;border-radius:8px;padding:14px 28px;font-size:32px;font-weight:bold;letter-spacing:8px;font-family:'Courier New',monospace;color:#111111;">%s</div>
                </td></tr>
                <tr><td style="padding:20px 24px 8px 24px;font-size:14px;line-height:1.5;color:#444444;">
                <p style="margin:0 0 12px 0;">O código vale por <strong>%d minutos</strong> e só pode ser usado uma vez.</p>
                <p style="margin:0;">Não pediu essa alteração? Ignore este e-mail: sua senha continua a mesma.</p>
                </td></tr>
                <tr><td style="padding:16px 24px 24px 24px;font-size:12px;line-height:1.5;color:#888888;border-top:1px solid #eeeeee;">
                Por segurança, nunca compartilhe este código. A equipe da %s não pede o código por nenhum canal.
                </td></tr>
                </table>
                </td></tr>
                </table>
                </body>
                </html>
                """.formatted(LOJA, cumprimento, c, validadeMinutos, LOJA);
    }

    private static String saudacaoTexto(String nome) {
        if (nome == null || nome.isBlank()) return "Olá,";
        String primeiro = nome.trim().split("\\s+")[0];
        return "Olá, " + primeiro + ",";
    }
}
