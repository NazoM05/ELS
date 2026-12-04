package com.example.nazomocambique.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Cria as contas de teste "admin", "separador" e "user" (senha 1234) nos perfis dev e render, sem sobrescrever
 * contas já existentes. No render o H2 é em memória e recomeça vazio a cada início, então elas são recriadas sempre.
 * O perfil prod (PostgreSQL) NÃO cria estas contas.
 */
@Component
@Profile({"dev", "render"})
public class UsuariosDevInitializer implements CommandLineRunner {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuariosDevInitializer(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }


    @Override
    public void run(String... args) {
        criarSeAusente("admin", "admin@dev.local", "Administrador Dev", "ROLE_ADMIN");
        criarSeAusente("separador", "separador@dev.local", "Separador Dev", "ROLE_SEPARADOR");
        criarSeAusente("user", "user@dev.local", "Usuário Dev", "ROLE_USUARIO");
    }


    private void criarSeAusente(String username, String email, String nome, String role) {
        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            return; // Não altera senha, dados ou perfil de contas existentes.
        }
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setEmail(email);
        usuario.setNome(nome);
        usuario.setSenha(passwordEncoder.encode("1234"));
        usuario.setRole(role);
        usuario.setAtivo(true);
        usuarioRepository.save(usuario);
    }
}
