package com.example.nazomocambique.securityconfig;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;

import com.example.nazomocambique.config.AsaasProperties;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.ContaService;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	/** Perfis (sem o prefixo ROLE_) que podem abrir a tela de separação e ler/alterar os dados dela. */
	public static final String[] PERFIS_SEPARACAO = { "ADMIN", "SEPARADOR" };

	/**
	 * Quem está logado mas não tem o perfil certo: páginas vão para /acesso-negado; chamadas de dados
	 * (JSON ou POST, como o quadro da separação) recebem 403 com uma mensagem curta.
	 */
	static AccessDeniedHandler acessoNegado() {
		return (request, response, e) -> {
			String accept = request.getHeader("Accept");
			// Formulário comum cujo token CSRF venceu (página aberta há muito tempo ou sessão expirada):
			// mostra uma página explicando, em vez de um JSON cru. Chamadas de dados (fetch) seguem com o 403 em JSON.
			if (e instanceof CsrfException && accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)) {
				response.sendRedirect(request.getContextPath() + "/acesso-negado?motivo=csrf");
				return;
			}
			boolean chamadaDeDados = !"GET".equalsIgnoreCase(request.getMethod())
					|| (accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE));
			if (chamadaDeDados) {
				response.setStatus(403);
				response.setContentType("application/json;charset=UTF-8");
				response.getWriter().write("{\"erro\":\"Acesso negado.\"}");
			} else {
				response.sendRedirect(request.getContextPath() + "/acesso-negado");
			}
		};
	}
	
	/**
	 * Depois do login: o separador (que não é admin) vai direto para a separação de pedidos, a única área dele;
	 * o admin vai sempre para o painel (/admin/dashboard); os demais seguem para a página que tentaram abrir ou, se não
	 * houve, para o início.
	 */
	static AuthenticationSuccessHandler aposLogin() {
		SavedRequestAwareAuthenticationSuccessHandler padrao = new SavedRequestAwareAuthenticationSuccessHandler();
		padrao.setDefaultTargetUrl("/");
		return (request, response, authentication) -> {
			boolean separador = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_SEPARADOR".equals(a.getAuthority()));
			boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
			// ADMIN sempre entra no painel central, mesmo quando também possui a autoridade SEPARADOR.
			if (admin) {
				response.sendRedirect(request.getContextPath() + "/admin/dashboard");
				return;
			}
			if (separador) {
				response.sendRedirect(request.getContextPath() + "/admin/separacao");
				return;
			}
			padrao.onAuthenticationSuccess(request, response, authentication);
		};
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, UsuarioRepository usuarioRepository, AsaasProperties asaasProps,
			org.springframework.context.ApplicationContext contexto) {
		LimiteLoginFilter limiteLogin = new LimiteLoginFilter();
		http
		// CSRF ligado para TODA operação que altera dados (POST, PUT, PATCH, DELETE), inclusive login e logout.
		// Só ficam de fora: o webhook do Asaas (chamada de servidor para servidor, sem cookie de sessão; ele se
		// autentica pelo token do cabeçalho, conferido no AsaasWebhookTokenFilter antes de ler o corpo) e o console H2, que só existe no perfil dev
		// (nos demais perfis fica desligado), exige ADMIN e traz o próprio controle de sessão.
		// Os formulários Thymeleaf (th:action) recebem o token sozinhos; chamadas fetch precisam enviá-lo no cabeçalho.
		.csrf(csrf -> csrf.ignoringRequestMatchers(
				PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/webhooks/asaas"),
				PathPatternRequestMatcher.withDefaults().matcher("/h2-console/**")))
		// Webhook do Asaas: o token do cabeçalho é conferido antes de qualquer leitura do corpo da requisição
		.addFilterBefore(new AsaasWebhookTokenFilter(asaasProps), CsrfFilter.class)
		.addFilterBefore(new LimiteRecuperacaoSenhaFilter(), CsrfFilter.class)
		.addFilterBefore(limiteLogin, CsrfFilter.class)
		// Token CSRF (e sessão) criados antes de montar a página: ver CsrfAntecipadoFilter
		.addFilterAfter(new CsrfAntecipadoFilter(), CsrfFilter.class)
		// Conta desativada pelo admin perde a sessão aberta (antes da checagem de permissões)
		.addFilterBefore(new ContaAtivaFilter(usuarioRepository), AuthorizationFilter.class)
		.authorizeHttpRequests(auth -> auth 
				// Públicas: login/cadastro, a vitrine (home, busca e detalhes do produto) e os arquivos que ela usa
				.requestMatchers("/login", "/criar-conta", "/esqueci-senha", "/redefinir-senha", "/acesso-negado", "/error").permitAll()
				.requestMatchers("/", "/home", "/outlet", "/pesquisa", "/detalhes/**", "/favoritos").permitAll()
				// Coleções (Vice City, Tricolor, Urban Culture): públicas; o login só é pedido ao adicionar ao carrinho/comprar
				.requestMatchers("/colecao/**").permitAll()
				.requestMatchers("/sobre", "/frete-e-entrega", "/trocas-e-devolucoes", "/politica-de-privacidade", "/termos-e-condicoes").permitAll()
				.requestMatchers("/css/**", "/js/**", "/jshome.js", "/mapa-frete.js", "/institucional.js", "/reveal-scroll.js", "/img/**", "/brand/**", "/logo-site/**", "/campanha-img/**", "/favicon.ico").permitAll()
				// Webhook do Asaas: sem login; o token de autenticação é conferido no AsaasWebhookTokenFilter (e de novo no controller)
				.requestMatchers(HttpMethod.POST, "/webhooks/asaas").permitAll()
				.requestMatchers(HttpMethod.POST, "/produto/*/avise-me").permitAll()
				// Console H2 (só existe nos perfis em que está ligado; PathRequest.toH2Console() exigia o bean e quebrava no Render)
				.requestMatchers("/h2-console", "/h2-console/**").hasRole("ADMIN")
				// Separação de pedidos: somente ADMIN e SEPARADOR (precisa vir antes da regra geral de /admin/**)
				.requestMatchers("/admin/separacao", "/admin/separacao/**").hasAnyRole(PERFIS_SEPARACAO)
				.requestMatchers("/admin/**").hasRole("ADMIN")
				// Carteira, meus pedidos, checkout e pedidos do cliente: o SEPARADOR (que só trabalha na separação) não entra
				.requestMatchers("/carteira", "/carteira/**", "/meus-pedidos", "/meus-pedidos/**", "/checkout", "/checkout/**", "/pedido/**").hasAnyRole("ADMIN", "USUARIO")
				.requestMatchers("/minha-conta/**").hasAnyRole("ADMIN", "USUARIO")
				.requestMatchers(HttpMethod.POST, "/produto/*/avaliar").hasAnyRole("ADMIN", "USUARIO")
				.anyRequest().authenticated()
				
		  )
		 .exceptionHandling(ex -> ex.accessDeniedHandler(acessoNegado())
				 .authenticationEntryPoint(new PaginaInexistenteEntryPoint(contexto)))
		 .formLogin(form -> form
	    			.loginPage("/login")
	    			.loginProcessingUrl("/perform_login")
	    			.successHandler(aposLogin())
	                .failureHandler(limiteLogin.falhaDeLogin())
	    			.permitAll()
	    		)
	            .logout(logout -> logout
	                // Sair é POST com token CSRF (o menu usa um formulário); um link GET deixaria qualquer site
	                // de terceiros deslogar o cliente com uma simples imagem ou redirecionamento.
	                .logoutUrl("/logout")
	                .logoutSuccessUrl("/login?logout=true")
	                .permitAll()
	            )
	            .headers(headers -> headers
	                .frameOptions(frame -> frame.sameOrigin())
	                // Não vaza o caminho completo (ex.: /pedido/123) para sites externos
	                .referrerPolicy(r -> r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
	                .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=(), payment=()"))
	                // CSP mínima que não depende de scripts: sem plugins, sem <base> trocado, formulários só para a loja,
	                // e só a própria loja pode embutir as páginas.
	                .contentSecurityPolicy(csp -> csp.policyDirectives(
	                        "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'self'"))
	            )
	            .httpBasic(basic -> basic.disable());
		
		return http.build();
	}
	
	@Bean 
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
	
	@Bean
	AuthenticationManager authenticationManager(ContaService userDetailsService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}
} 
