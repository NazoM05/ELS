package com.example.nazomocambique.securityconfig;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.nazomocambique.config.AsaasProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Primeira barreira do webhook do Asaas: confere o token do cabeçalho {@code asaas-access-token} ANTES de o corpo
 * ser lido. Sem isto, o Spring converteria o JSON da requisição (de qualquer pessoa na internet) antes de o
 * controlador chegar a olhar o token. Também recusa corpos declarados acima do limite.
 * Registrado só na cadeia do Spring Security (SecurityConfig), por isso não é um @Component.
 */
public class AsaasWebhookTokenFilter extends OncePerRequestFilter {

	public static final String CAMINHO = "/webhooks/asaas";
	public static final String CABECALHO_TOKEN = "asaas-access-token";
	/** O aviso do Asaas tem poucos KB; 64 KB é folga de sobra. */
	static final long LIMITE_CORPO_BYTES = 64 * 1024;

	private static final Logger log = LoggerFactory.getLogger(AsaasWebhookTokenFilter.class);

	private final AsaasProperties props;

	public AsaasWebhookTokenFilter(AsaasProperties props) {
		this.props = props;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		return !(CAMINHO.equals(caminho) && "POST".equalsIgnoreCase(request.getMethod()));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!props.tokenWebhookValido(request.getHeader(CABECALHO_TOKEN))) {
			log.warn("Webhook Asaas recusado: token ausente ou inválido.");
			response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
			return;
		}
		if (request.getContentLengthLong() > LIMITE_CORPO_BYTES) {
			log.warn("Webhook Asaas recusado: corpo acima de {} bytes.", LIMITE_CORPO_BYTES);
			response.setStatus(413);
			return;
		}
		chain.doFilter(request, response);
	}
}
