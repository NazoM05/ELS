package com.example.nazomocambique.service;


import java.io.UnsupportedEncodingException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.CodigoRedefinicaoSenha;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

@Service
public class RedefinicaoSenhaService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int VALIDADE_MINUTOS = 15;
    /** Erros permitidos para UM código; ao chegar aqui o código fica inutilizável. */
    private static final int MAX_TENTATIVAS = 5;
    /**
     * Erros permitidos por conta numa janela, SOMANDO todos os códigos: pedir um código novo não devolve tentativas.
     * Com 10 erros/hora, adivinhar um código de 6 dígitos fica em torno de 0,02% por dia.
     */
    private static final int MAX_FALHAS_POR_JANELA = 10;
    private static final int JANELA_FALHAS_MINUTOS = 60;
    /** Códigos enviados por conta na janela (evita encher a caixa de entrada de alguém com e-mails). */
    private static final int MAX_SOLICITACOES_POR_JANELA = 3;
    private static final int JANELA_SOLICITACOES_MINUTOS = 60;
    private static final int INTERVALO_REENVIO_SEGUNDOS = 60;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    private final UsuarioRepository usuarios;
    private final CodigoRedefinicaoSenhaRepository codigos;
    private final PasswordEncoder encoder;
    private final JavaMailSender mailSender;
    private final String remetente;
    private final String smtpHost;
    private final String smtpUsuario;
    private final String smtpSenha;


    public RedefinicaoSenhaService(UsuarioRepository usuarios, CodigoRedefinicaoSenhaRepository codigos,
            PasswordEncoder encoder, JavaMailSender mailSender,
            @Value("${app.mail.from:${spring.mail.username:}}") String remetente,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsuario,
            @Value("${spring.mail.password:}") String smtpSenha) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.encoder = encoder;
        this.mailSender = mailSender;
        this.remetente = remetente;
        this.smtpHost = smtpHost == null ? "" : smtpHost.trim();
        this.smtpUsuario = smtpUsuario == null ? "" : smtpUsuario.trim();
        this.smtpSenha = smtpSenha == null ? "" : smtpSenha;
    }

    /** Indica se há parâmetros mínimos para tentar uma conexão SMTP real. */
    public boolean emailConfigurado() {
        return !smtpHost.isBlank() && !smtpUsuario.isBlank() && !smtpSenha.isBlank()
                && remetente != null && !remetente.isBlank();
    }


    @Transactional
    public void solicitar(String email) {
        String normalizado = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(normalizado).matches()) return;
        if (!emailConfigurado()) {
            throw new IllegalStateException("Serviço de e-mail não configurado: informe SMTP_HOST, SMTP_USERNAME, SMTP_PASSWORD e SMTP_FROM.");
        }
        Usuario usuario = usuarios.findByUsernameIgnoreCase(normalizado).orElse(null);
        // Resposta sempre genérica para não revelar se a conta existe: todo "não envia" abaixo é silencioso.
        if (usuario == null || !usuario.getAtivo()) return;

        LocalDateTime agora = LocalDateTime.now();
        // Linha travada: duas solicitações simultâneas não furam o intervalo nem o limite por hora.
        CodigoRedefinicaoSenha registro = codigos.findComBloqueioByUsuario(usuario).orElse(null);
        if (registro != null) {
            if (registro.getCriadoEm().isAfter(agora.minusSeconds(INTERVALO_REENVIO_SEGUNDOS))) return;
            if (registro.solicitacoesNaJanela(agora, JANELA_SOLICITACOES_MINUTOS) >= MAX_SOLICITACOES_POR_JANELA) return;
        }

        String codigo = String.format("%06d", RANDOM.nextInt(1_000_000));
        String hash = encoder.encode(codigo);
        LocalDateTime expiraEm = agora.plusMinutes(VALIDADE_MINUTOS);
        if (registro == null) {
            registro = new CodigoRedefinicaoSenha(usuario, hash, agora, expiraEm);
        } else {
            // Mesma linha, segredo novo: os erros já gastos na janela continuam contando.
            registro.renovar(hash, agora, expiraEm);
        }
        registro.registrarSolicitacao(agora, JANELA_SOLICITACOES_MINUTOS);
        codigos.save(registro);

        // Se o envio falhar a exceção desfaz a transação inteira (código e contadores voltam ao que eram).
        String destino = usuario.getEmail() == null || usuario.getEmail().isBlank() ? usuario.getUsername() : usuario.getEmail();
        try {
            MimeMessage mensagem = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(mensagem, true, "UTF-8");
            if (remetente != null && !remetente.isBlank()) h.setFrom(remetente, "Estilo London Store");
            h.setTo(destino);
            h.setSubject(EmailRecuperacaoSenha.ASSUNTO);
            h.setText(EmailRecuperacaoSenha.texto(usuario.getNome(), codigo, VALIDADE_MINUTOS),
                    EmailRecuperacaoSenha.html(usuario.getNome(), codigo, VALIDADE_MINUTOS));
            mailSender.send(mensagem);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new IllegalStateException("Não foi possível montar o e-mail de recuperação.", e);
        }
    }


    @Transactional
    public boolean redefinir(String email, String codigo, String novaSenha, String confirmacao) {
        String normalizado = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarios.findByUsernameIgnoreCase(normalizado).orElse(null);
        if (usuario == null || !usuario.getAtivo()) return false;
        // Linha travada: requisições paralelas esperam a anterior gravar o erro, então não existe "5 tentativas
        // lendo 0 ao mesmo tempo". Sem código pedido não há linha e, portanto, nada a adivinhar.
        CodigoRedefinicaoSenha registro = codigos.findComBloqueioByUsuario(usuario).orElse(null);
        LocalDateTime agora = LocalDateTime.now();
        if (registro == null || registro.isUtilizado() || registro.estaExpirado(agora)) return false;
        // Limites checados ANTES de comparar o código: barato (sem bcrypt) e nem o código certo passa depois do limite.
        if (registro.getTentativas() >= MAX_TENTATIVAS
                || registro.falhasNaJanela(agora, JANELA_FALHAS_MINUTOS) >= MAX_FALHAS_POR_JANELA) return false;
        if (codigo == null || !encoder.matches(codigo.trim(), registro.getCodigoHash())) {
            registro.registrarFalha(agora, JANELA_FALHAS_MINUTOS);
            codigos.save(registro);
            return false;
        }
        if (novaSenha == null || novaSenha.length() < 8 || novaSenha.length() > 64
                || novaSenha.chars().noneMatch(Character::isLetter)
                || novaSenha.chars().noneMatch(Character::isDigit)
                || confirmacao == null || !novaSenha.equals(confirmacao)) return false;
        usuario.setSenha(encoder.encode(novaSenha));
        usuarios.save(usuario);
        registro.marcarUtilizado();
        registro.zerarFalhas();
        codigos.save(registro);
        return true;
    }
}
