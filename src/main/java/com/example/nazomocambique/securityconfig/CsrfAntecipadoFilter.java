package com.example.nazomocambique.securityconfig;

import java.io.IOException;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gera o token CSRF (e a sessão que o guarda) ANTES de a página ser montada.
 * <p>
 * O Spring Security só cria o token quando um formulário pede. Numa página grande (ex.: produto com o formulário
 * "Avise-me"), o começo do HTML já foi enviado quando o Thymeleaf chega ao formulário; criar a sessão nessa hora falha
 * ("Cannot create a session after the response has been committed") e o visitante recebe a página cortada, sem o
 * script do fim: miniaturas, zoom e tamanhos não respondem ao toque. Só para páginas HTML (GET com Accept text/html).
 */
public class CsrfAntecipadoFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if ("GET".equals(request.getMethod())) {
			String accept = request.getHeader("Accept");
			if (accept != null && accept.contains("text/html")) {
				Object token = request.getAttribute(CsrfToken.class.getName());
				if (token instanceof CsrfToken csrf) {
					csrf.getToken();
				}
			}
		}
		chain.doFilter(request, response);
	}
}
