package com.example.nazomocambique.securityconfig;

import java.io.IOException;
import java.time.Duration;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Freio contra força bruta no login: 10 senhas erradas para a MESMA conta em 15 minutos bloqueiam novas tentativas
 * dessa conta até a janela esvaziar (a conta não é desativada; basta esperar). A chave é o e-mail digitado, então
 * trocar de IP (ou forjar X-Forwarded-For) não ajuda. Também limita o IP a 50 tentativas em 15 minutos.
 * As falhas são contadas pelo handler de falha (falhaDeLogin), registrado no formLogin do SecurityConfig.
 */
public class LimiteLoginFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(LimiteLoginFilter.class);
	public static final String CAMINHO = "/perform_login";

	private final LimitadorTentativas porConta = new LimitadorTentativas(10, Duration.ofMinutes(15));
	private final LimitadorTentativas porIp = new LimitadorTentativas(50, Duration.ofMinutes(15));

	static String conta(HttpServletRequest request) {
		String u = request.getParameter("username");
		return u == null ? "" : u.trim().toLowerCase(Locale.ROOT);
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		return !(CAMINHO.equals(caminho) && "POST".equalsIgnoreCase(request.getMethod()));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (porConta.bloqueado(conta(request)) || porIp.bloqueado(request.getRemoteAddr())) {
			log.warn("Login bloqueado temporariamente por excesso de senhas erradas.");
			response.sendRedirect(request.getContextPath() + "/login?bloqueado=true");
			return;
		}
		chain.doFilter(request, response);
	}

	/** Conta a falha e volta para a tela de login com o aviso de sempre. */
	public AuthenticationFailureHandler falhaDeLogin() {
		return (HttpServletRequest request, HttpServletResponse response, AuthenticationException e) -> {
			porConta.registrar(conta(request));
			porIp.registrar(request.getRemoteAddr());
			response.sendRedirect(request.getContextPath() + "/login?error=true");
		};
	}
}
