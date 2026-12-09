package com.example.nazomocambique.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Recuperação de acesso de um ADMINISTRADOR que perdeu a senha, sem mexer no banco à mão.
 *
 * <p>Uso (só quem tem acesso ao painel do Render pode fazer):
 * <ol>
 * <li>Em Environment do serviço, crie {@code ADMIN_RECUPERAR_LOGIN} (o login da conta, ex.: admin) e
 * {@code ADMIN_RECUPERAR_SENHA} (a senha nova: 8 a 64 caracteres, com letra e número) e salve. O Render reinicia.</li>
 * <li>Na subida, a senha da conta é trocada e a conta é reativada. O log diz se deu certo (nunca mostra a senha).</li>
 * <li>Entre no site com a senha nova e APAGUE as duas variáveis.</li>
 * </ol>
 * Só vale para conta que já é administrador (nunca promove cliente). Sem as duas variáveis, não faz nada.
 */
@Component
public class RecuperarAdministrador implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(RecuperarAdministrador.class);

	private final UsuarioRepository usuarios;
	private final PasswordEncoder encoder;
	private final String login;
	private final String senha;

	public RecuperarAdministrador(UsuarioRepository usuarios, PasswordEncoder encoder,
			@Value("${ADMIN_RECUPERAR_LOGIN:}") String login, @Value("${ADMIN_RECUPERAR_SENHA:}") String senha) {
		this.usuarios = usuarios;
		this.encoder = encoder;
		this.login = login == null ? "" : login.trim();
		this.senha = senha == null ? "" : senha.trim();
	}

	@Override
	public void run(ApplicationArguments args) {
		if (login.isBlank() && senha.isBlank()) {
			return;
		}
		if (login.isBlank() || senha.isBlank()) {
			log.warn("Recuperação de admin NÃO feita: defina ADMIN_RECUPERAR_LOGIN e ADMIN_RECUPERAR_SENHA juntos.");
			return;
		}
		if (senha.length() < 8 || senha.length() > 64 || senha.chars().noneMatch(Character::isLetter)
				|| senha.chars().noneMatch(Character::isDigit)) {
			log.warn("Recuperação de admin NÃO feita: ADMIN_RECUPERAR_SENHA precisa ter de 8 a 64 caracteres, com letra e número.");
			return;
		}
		Usuario u = usuarios.findAll().stream()
				.filter(x -> login.equalsIgnoreCase(x.getUsername()) || login.equalsIgnoreCase(x.getEmail()))
				.findFirst().orElse(null);
		if (u == null || !"ROLE_ADMIN".equals(u.getRole())) {
			log.warn("Recuperação de admin NÃO feita: não existe administrador com o login informado.");
			return;
		}
		u.setSenha(encoder.encode(senha));
		u.setAtivo(true);
		usuarios.save(u);
		log.warn("Senha do administrador '{}' redefinida pelas variáveis ADMIN_RECUPERAR_*. Entre no site e APAGUE as duas variáveis no Render.",
				u.getUsername());
	}
}
