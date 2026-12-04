package com.example.nazomocambique.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

/**
 * Envio de e-mails de pedido pelo SMTP configurado (SMTP_HOST, SMTP_USERNAME, SMTP_PASSWORD, SMTP_FROM).
 * Roda em outra thread: um SMTP lento ou fora do ar nunca trava nem desfaz a compra, o pagamento ou a atualização.
 */
@Service
public class EnvioEmail {

	private static final Logger LOG = LoggerFactory.getLogger(EnvioEmail.class);

	private final JavaMailSender mailSender;
	private final String remetente;
	private final String host;
	private final String usuario;
	private final String senha;

	public EnvioEmail(JavaMailSender mailSender,
			@Value("${app.mail.from:${spring.mail.username:}}") String remetente,
			@Value("${spring.mail.host:}") String host,
			@Value("${spring.mail.username:}") String usuario,
			@Value("${spring.mail.password:}") String senha) {
		this.mailSender = mailSender;
		this.remetente = remetente == null ? "" : remetente.trim();
		this.host = host == null ? "" : host.trim();
		this.usuario = usuario == null ? "" : usuario.trim();
		this.senha = senha == null ? "" : senha;
	}

	/** Há o mínimo para tentar uma conexão SMTP real? */
	public boolean configurado() {
		return !host.isBlank() && !usuario.isBlank() && !senha.isBlank() && !remetente.isBlank();
	}

	@Async
	public void enviar(MensagemEmail m) {
		if (!configurado()) {
			LOG.warn("E-mail de pedido não enviado: SMTP não configurado.");
			return;
		}
		try {
			MimeMessage mensagem = mailSender.createMimeMessage();
			MimeMessageHelper h = new MimeMessageHelper(mensagem, true, "UTF-8");
			h.setFrom(remetente, "Estilo London Store");
			h.setTo(m.para());
			h.setSubject(m.assunto());
			h.setText(m.texto(), m.html());
			mailSender.send(mensagem);
		} catch (Exception e) {
			// Só o tipo e a mensagem: nada de senha, código ou dados do cliente.
			LOG.warn("Falha ao enviar e-mail de pedido: {}: {}", e.getClass().getSimpleName(), e.getMessage());
		}
	}
}
