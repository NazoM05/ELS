package com.example.nazomocambique.securityconfig;

import java.io.IOException;

import org.springframework.context.ApplicationContext;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Visitante sem login abrindo um endereço que NÃO existe recebe a página 404 (mascote perdido), e não a tela de login.
 * Endereço que existe e exige login continua levando ao login, como antes.
 */
public class PaginaInexistenteEntryPoint implements AuthenticationEntryPoint {

	private final ApplicationContext contexto;
	private final AuthenticationEntryPoint login = new LoginUrlAuthenticationEntryPoint("/login");

	public PaginaInexistenteEntryPoint(ApplicationContext contexto) {
		this.contexto = contexto;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
			throws IOException, jakarta.servlet.ServletException {
		if (!existe(request)) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		if ("XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
			response.sendError(HttpServletResponse.SC_UNAUTHORIZED); // chamada de script: 401, como o padrão do Spring
			return;
		}
		login.commence(request, response, e);
	}

	boolean existe(HttpServletRequest request) {
		for (RequestMappingHandlerMapping m : contexto.getBeansOfType(RequestMappingHandlerMapping.class).values()) {
			try {
				if (m.getHandler(request) != null) {
					return true;
				}
			} catch (Exception ex) {
				// rota existe mas com outro método (ex.: GET numa rota só POST): trata como existente
				return true;
			}
		}
		return false;
	}
}
