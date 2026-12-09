package com.example.nazomocambique.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testes-unitarios")
@Transactional
class RecuperarAdministradorTests {

	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private PasswordEncoder encoder;

	private Usuario conta(String login, String role) {
		Usuario u = new Usuario();
		u.setUsername(login);
		u.setEmail(login + "@teste.com");
		u.setNome("Teste");
		u.setRole(role);
		u.setSenha(encoder.encode("SenhaVelha1"));
		u.setAtivo(false);
		return usuarios.save(u);
	}

	@Test
	void redefineASenhaDoAdminEReativa() {
		Usuario admin = conta("chefe" + System.nanoTime(), "ROLE_ADMIN");
		new RecuperarAdministrador(usuarios, encoder, admin.getUsername(), "NovaSenha123").run(null);
		Usuario lido = usuarios.findById(admin.getId()).orElseThrow();
		assertTrue(encoder.matches("NovaSenha123", lido.getSenha()));
		assertTrue(lido.getAtivo());
	}

	@Test
	void naoMexeEmClienteNemComSenhaFraca() {
		Usuario cliente = conta("cliente" + System.nanoTime(), "ROLE_USUARIO");
		new RecuperarAdministrador(usuarios, encoder, cliente.getUsername(), "NovaSenha123").run(null);
		assertTrue(encoder.matches("SenhaVelha1", usuarios.findById(cliente.getId()).orElseThrow().getSenha()));

		Usuario admin = conta("chefe" + System.nanoTime(), "ROLE_ADMIN");
		new RecuperarAdministrador(usuarios, encoder, admin.getUsername(), "curta").run(null);
		assertFalse(encoder.matches("curta", usuarios.findById(admin.getId()).orElseThrow().getSenha()));
	}
}
