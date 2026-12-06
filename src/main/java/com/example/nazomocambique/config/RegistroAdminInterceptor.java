package com.example.nazomocambique.config;

import java.security.Principal;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.RequestContextUtils;

import com.example.nazomocambique.service.RegistroAdminService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Registra cada POST do painel (/admin/**) depois que ele termina: quem fez, a ação e um detalhe curto tirado de
 * campos não sensíveis do formulário (nome, código, seção, situação). Falhou (exceção, erro HTTP ou mensagem de erro
 * na tela) = registrado como "não concluída".
 */
@Component
public class RegistroAdminInterceptor implements HandlerInterceptor {

	/** Só estes campos podem ir para o detalhe (nunca senha, token, chave Pix, CPF...). */
	private static final String[] CAMPOS_DETALHE = { "nome", "codigo", "secao", "status", "ativo" };

	private final RegistroAdminService registro;

	public RegistroAdminInterceptor(RegistroAdminService registro) {
		this.registro = registro;
	}

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
		if (!"POST".equalsIgnoreCase(request.getMethod())) {
			return;
		}
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		if (!caminho.startsWith("/admin/")) {
			return;
		}
		Principal p = request.getUserPrincipal();
		FlashMap flash = RequestContextUtils.getOutputFlashMap(request);
		boolean sucesso = ex == null && response.getStatus() < 400 && (flash == null || !flash.containsKey("erro"));
		registro.registrar(p == null ? null : p.getName(), caminho, detalhe(request, caminho), sucesso);
	}

	static String detalhe(HttpServletRequest request, String caminho) {
		StringBuilder sb = new StringBuilder();
		for (String campo : CAMPOS_DETALHE) {
			String v = request.getParameter(campo);
			if (v != null && !v.isBlank()) {
				if (sb.length() > 0) sb.append(" · ");
				sb.append(campo).append(": ").append(v.length() > 80 ? v.substring(0, 80) + "…" : v.strip());
			}
		}
		// identificadores no caminho (ex.: /admin/pedidos/EL-261206-ABCD/atualizar, /admin/avaliacoes/12/aprovar)
		String[] partes = caminho.split("/");
		for (String parte : partes) {
			if (parte.matches("\\d{1,18}|[A-Z]{2}-\\d{6}-[A-Z0-9]{4,}")) {
				if (sb.length() > 0) sb.append(" · ");
				sb.append(parte);
			}
		}
		return sb.toString();
	}
}
