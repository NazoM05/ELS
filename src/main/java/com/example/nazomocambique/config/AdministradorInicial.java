package com.example.nazomocambique.config;

import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.ContaService;

/**
 * Cria o PRIMEIRO administrador a partir de variáveis de ambiente, e só isso.
 * Nenhuma credencial vem no código nem no data.sql: sem {@code ADMIN_INICIAL_EMAIL} e
 * {@code ADMIN_INICIAL_SENHA} nada é criado. Também não faz nada se já existe um administrador ativo
 * ou se o e-mail já pertence a outra conta (nunca promove conta existente).
 */
@Component
public class AdministradorInicial implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);
	private static final Pattern FORMATO_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final String email;
	private final String senha;

	public AdministradorInicial(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
			@Value("${app.admin-inicial.email:}") String email, @Value("${app.admin-inicial.senha:}") String senha) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		// Valores colados no painel do Render costumam vir com espaço ou quebra de linha nas pontas
		this.email = email == null ? "" : email.trim();
		this.senha = senha == null ? "" : senha.trim();
	}

	@Override
	public void run(ApplicationArguments args) {
		if (email.isBlank() && senha.isBlank()) {
			log.warn("Administrador inicial NÃO criado: ADMIN_INICIAL_EMAIL e ADMIN_INICIAL_SENHA não estão definidos "
					+ "(no Render: Environment do serviço). Sem eles, a conta admin não existe.");
			return;
		}
		if (email.isBlank() || senha.isBlank()) {
			log.warn("Administrador inicial NÃO criado: defina ADMIN_INICIAL_EMAIL e ADMIN_INICIAL_SENHA juntos "
					+ "(falta {}).", email.isBlank() ? "ADMIN_INICIAL_EMAIL" : "ADMIN_INICIAL_SENHA");
			return;
		}
		if (usuarioRepository.countByRoleAndAtivoTrue("ROLE_ADMIN") > 0) {
			return;
		}
		String login = ContaService.normalizarEmail(email);
		if (!FORMATO_EMAIL.matcher(login).matches() || !senhaValida(senha)) {
			log.warn("Administrador inicial NÃO criado: ADMIN_INICIAL_EMAIL inválido ou ADMIN_INICIAL_SENHA fora da regra "
					+ "(8 a 64 caracteres, com letra e número).");
			return;
		}
		if (usuarioRepository.existsByUsernameIgnoreCase(login)) {
			log.warn("Administrador inicial NÃO criado: já existe uma conta com o e-mail informado.");
			return;
		}
		Usuario admin = new Usuario();
		admin.setNome("Administrador");
		admin.setUsername(login);
		admin.setEmail(login);
		admin.setSenha(passwordEncoder.encode(senha));
		admin.setRole("ROLE_ADMIN");
		admin.setAtivo(true);
		usuarioRepository.save(admin);
		log.info("Administrador inicial criado a partir das variáveis de ambiente.");
	}

	private static boolean senhaValida(String s) {
		return s.length() >= 8 && s.length() <= 64
				&& s.chars().anyMatch(Character::isLetter) && s.chars().anyMatch(Character::isDigit);
	}
}
