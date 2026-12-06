package com.example.nazomocambique.securityconfig;

import java.io.IOException;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Limite por IP nos POSTs da recuperação de senha (/esqueci-senha e /redefinir-senha), somando todas as tentativas.
 * O IP vem de getRemoteAddr(): no Render o Spring já troca pelo IP real do cliente (server.forward-headers-strategy=framework).
 * Registrado só na cadeia do Spring Security (SecurityConfig).
 */
public class LimiteRecuperacaoSenhaFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(LimiteRecuperacaoSenhaFilter.class);

	private final LimitadorTentativas pedidos = new LimitadorTentativas(10, Duration.ofHours(1));
	private final LimitadorTentativas redefinicoes = new LimitadorTentativas(20, Duration.ofHours(1));

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		if (!"POST".equalsIgnoreCase(request.getMethod())) return true;
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		return !("/esqueci-senha".equals(caminho) || "/redefinir-senha".equals(caminho));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		LimitadorTentativas limite = "/esqueci-senha".equals(caminho) ? pedidos : redefinicoes;
		if (!limite.registrar(request.getRemoteAddr())) {
			log.warn("Recuperação de senha: limite por IP atingido em {}.", caminho);
			response.setStatus(429);
			response.setHeader("Retry-After", "3600");
			response.setContentType("text/plain;charset=UTF-8");
			response.getWriter().write("Muitas tentativas. Aguarde um pouco antes de tentar de novo.");
			return;
		}
		chain.doFilter(request, response);
	}
}
