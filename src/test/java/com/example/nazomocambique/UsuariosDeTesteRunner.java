package com.example.nazomocambique;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Contas fixas só para os testes ("admin", "user" e "separador"). Antes o data.sql criava essas contas com uma
 * senha conhecida em toda inicialização; agora elas existem apenas no classpath de teste, com senha aleatória
 * descartada (os testes entram por @WithMockUser, nunca pelo formulário).
 */
@Component
class UsuariosDeTesteRunner implements ApplicationRunner {

	private final UsuarioRepository usuarios;
	private final PasswordEncoder encoder;

	UsuariosDeTesteRunner(UsuarioRepository usuarios, PasswordEncoder encoder) {
		this.usuarios = usuarios;
		this.encoder = encoder;
	}

	@Override
	public void run(ApplicationArguments args) {
		criar("admin", "Administrador", "ROLE_ADMIN");
		criar("user", "Usuário", "ROLE_USUARIO");
		criar("separador", "Separador", "ROLE_SEPARADOR");
	}

	private void criar(String username, String nome, String role) {
		if (usuarios.findByUsername(username).isPresent()) {
			return;
		}
		Usuario u = new Usuario();
		u.setUsername(username);
		u.setNome(nome);
		u.setRole(role);
		u.setAtivo(true);
		u.setSenha(encoder.encode(java.util.UUID.randomUUID().toString()));
		usuarios.save(u);
	}
}
