package com.example.nazomocambique.securityconfig;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.nazomocambique.repository.UsuarioRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Derruba a sessão de quem foi desativado pelo administrador. Sem isto, a desativação só valeria no próximo
 * login (o Spring confere "ativo" apenas ao autenticar) e a pessoa seguiria usando a sessão que já estava aberta.
 * Registrado só na cadeia do Spring Security (SecurityConfig), por isso não é um @Component.
 */
public class ContaAtivaFilter extends OncePerRequestFilter {

	/** Arquivos estáticos não precisam da checagem (evita uma consulta por imagem/CSS). */
	private static final List<String> PREFIXOS_ESTATICOS = List.of("/css/", "/js/", "/img/", "/brand/", "/logo-site/",
			"/jshome.js", "/mapa-frete.js", "/institucional.js", "/reveal-scroll.js", "/favicon.ico");

	private final UsuarioRepository usuarioRepository;

	public ContaAtivaFilter(UsuarioRepository usuarioRepository) {
		this.usuarioRepository = usuarioRepository;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		return PREFIXOS_ESTATICOS.stream().anyMatch(caminho::startsWith);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
			var usuario = usuarioRepository.findByUsername(auth.getName());
			// O admin trocou o e-mail (login) da conta: a sessão aponta para o e-mail antigo, então encerra para a
			// pessoa entrar de novo com o e-mail novo.
			if (usuario.isEmpty() && auth.getPrincipal() instanceof AcessoUsuario) {
				new SecurityContextLogoutHandler().logout(request, response, auth);
				response.sendRedirect(request.getContextPath() + "/login?email=alterado");
				return;
			}
			if (usuario.map(u -> !u.getAtivo()).orElse(false)) {
				new SecurityContextLogoutHandler().logout(request, response, auth);
				response.sendRedirect(request.getContextPath() + "/login?desativada=true");
				return;
			}
			// O admin trocou o perfil da conta: a sessão guarda o perfil de quando a pessoa entrou, então
			// encerra para ela entrar de novo já com o perfil novo.
			boolean perfilMudou = usuario.map(u -> u.getRole() != null && auth.getAuthorities().stream()
					.noneMatch(a -> u.getRole().equals(a.getAuthority()))).orElse(false);
			if (perfilMudou) {
				new SecurityContextLogoutHandler().logout(request, response, auth);
				response.sendRedirect(request.getContextPath() + "/login?perfil=true");
				return;
			}
		}
		chain.doFilter(request, response);
	}
}
