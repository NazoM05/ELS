package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.CodigoRedefinicaoSenha;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Limites da recuperação de senha: erros por código, erros somados entre códigos (pedir outro código não devolve
 * tentativas), códigos enviados por hora, intervalo de reenvio e conta desativada.
 */
// Banco próprio: o data.sql e o UsuariosDeTesteRunner rodam de novo neste contexto
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:redefinicao-limites")
@Transactional
class RedefinicaoSenhaLimitesTests {

	private static final Pattern SEIS_DIGITOS = Pattern.compile("(\\d{6})");
	private static final String EMAIL = "recuperar.limites@exemplo.com";
	private static final String SENHA_ANTIGA = "SenhaAntiga1";
	private static final String SENHA_NOVA = "SenhaNova123";

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private CodigoRedefinicaoSenhaRepository codigos;

	@Autowired
	private PasswordEncoder encoder;

	/** E-mails "enviados": um JavaMailSender de mentira que só guarda as mensagens simples. */
	private final List<MimeMessage> enviados = new ArrayList<>();

	private RedefinicaoSenhaService service;
	private Usuario usuario;

	@BeforeEach
	void preparar() {
		JavaMailSender falso = (JavaMailSender) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] { JavaMailSender.class }, (proxy, metodo, args) -> {
					if ("createMimeMessage".equals(metodo.getName()) && (args == null || args.length == 0)) {
						return new MimeMessage((Session) null);
					}
					if ("send".equals(metodo.getName()) && args != null && args.length == 1
							&& args[0] instanceof MimeMessage mensagem) {
						enviados.add(mensagem);
					}
					return null;
				});
		service = new RedefinicaoSenhaService(usuarios, codigos, encoder, falso, "loja@exemplo.com",
				"smtp.exemplo.com", "usuario-smtp", "senha-smtp");

		Usuario u = new Usuario();
		u.setUsername(EMAIL);
		u.setEmail(EMAIL);
		u.setNome("Teste Recuperacao");
		u.setRole("ROLE_USUARIO");
		u.setAtivo(true);
		u.setSenha(encoder.encode(SENHA_ANTIGA));
		usuario = usuarios.save(u);
	}

	/** Junta o texto de todas as partes do e-mail (texto simples e HTML). */
	private static String textoDe(Part parte) {
		try {
			Object c = parte.getContent();
			if (c instanceof Multipart m) {
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < m.getCount(); i++) sb.append(textoDe(m.getBodyPart(i))).append('\n');
				return sb.toString();
			}
			return String.valueOf(c);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** Lê o código de 6 dígitos do último e-mail enviado. */
	private String ultimoCodigo() {
		assertFalse(enviados.isEmpty(), "nenhum e-mail foi enviado");
		Matcher m = SEIS_DIGITOS.matcher(textoDe(enviados.get(enviados.size() - 1)));
		assertTrue(m.find(), "o e-mail deveria trazer um código de 6 dígitos");
		return m.group(1);
	}

	/** Um código que com certeza não é o atual. */
	private String codigoErrado() {
		String certo = ultimoCodigo();
		return "000000".equals(certo) ? "111111" : "000000";
	}

	/** Faz de conta que o último código foi pedido há 5 minutos, para não esbarrar no intervalo de 1 minuto. */
	private void recuarRelogioDoUltimoPedido() {
		CodigoRedefinicaoSenha registro = codigos.findByUsuario(usuario).orElseThrow();
		LocalDateTime agora = LocalDateTime.now();
		registro.renovar(registro.getCodigoHash(), agora.minusMinutes(5), agora.plusMinutes(10));
		codigos.saveAndFlush(registro);
	}

	private boolean senhaAtualEh(String senha) {
		return encoder.matches(senha, usuarios.findById(usuario.getId()).orElseThrow().getSenha());
	}

	// ------------------------------------------------------------ caminho feliz

	@Test
	void codigoCorretoRedefineASenhaUmaUnicaVez() {
		service.solicitar(EMAIL);
		String codigo = ultimoCodigo();

		assertTrue(service.redefinir(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA));
		assertTrue(senhaAtualEh(SENHA_NOVA));

		assertFalse(service.redefinir(EMAIL, codigo, "OutraSenha456", "OutraSenha456"), "código de uso único");
		assertTrue(senhaAtualEh(SENHA_NOVA));
	}

	// ------------------------------------------------------------ limite por código

	@Test
	void quintoErroEsgotaOCodigoMesmoQueDepoisVenhaOCerto() {
		service.solicitar(EMAIL);
		String certo = ultimoCodigo();
		String errado = codigoErrado();

		for (int i = 0; i < 5; i++) {
			assertFalse(service.redefinir(EMAIL, errado, SENHA_NOVA, SENHA_NOVA));
		}
		assertFalse(service.redefinir(EMAIL, certo, SENHA_NOVA, SENHA_NOVA), "código esgotado não pode mais valer");
		assertTrue(senhaAtualEh(SENHA_ANTIGA));
	}

	// ------------------------------------------------------------ limite somado entre códigos

	@Test
	void pedirCodigoNovoNaoDevolveAsTentativasGastas() {
		// Código 1: 4 erros. Código 2: 4 erros. Código 3: 2 erros => 10 erros na janela, e o código 3
		// só teve 2 (abaixo do limite de 5 por código): quem barra aqui é o limite somado.
		service.solicitar(EMAIL);
		for (int i = 0; i < 4; i++) service.redefinir(EMAIL, codigoErrado(), SENHA_NOVA, SENHA_NOVA);

		recuarRelogioDoUltimoPedido();
		service.solicitar(EMAIL);
		assertEquals(2, enviados.size());
		for (int i = 0; i < 4; i++) service.redefinir(EMAIL, codigoErrado(), SENHA_NOVA, SENHA_NOVA);

		recuarRelogioDoUltimoPedido();
		service.solicitar(EMAIL);
		assertEquals(3, enviados.size());
		String certo = ultimoCodigo();
		for (int i = 0; i < 2; i++) service.redefinir(EMAIL, codigoErrado(), SENHA_NOVA, SENHA_NOVA);

		assertFalse(service.redefinir(EMAIL, certo, SENHA_NOVA, SENHA_NOVA),
				"10 erros na janela: nem o código certo deve passar");
		assertTrue(senhaAtualEh(SENHA_ANTIGA));
	}

	@Test
	void pedirCodigoNovoZeraOsErrosSoDoCodigoAntigo() {
		service.solicitar(EMAIL);
		for (int i = 0; i < 3; i++) service.redefinir(EMAIL, codigoErrado(), SENHA_NOVA, SENHA_NOVA);

		recuarRelogioDoUltimoPedido();
		service.solicitar(EMAIL);
		String novo = ultimoCodigo();

		// 3 erros na janela (abaixo de 10) e 0 no código novo: redefine normalmente
		assertTrue(service.redefinir(EMAIL, novo, SENHA_NOVA, SENHA_NOVA));
		assertTrue(senhaAtualEh(SENHA_NOVA));
	}

	// ------------------------------------------------------------ limite de envios

	@Test
	void umMinutoDeIntervaloEntreCodigosContinuaValendo() {
		service.solicitar(EMAIL);
		service.solicitar(EMAIL);
		assertEquals(1, enviados.size());
	}

	@Test
	void noMaximoTresCodigosPorHoraParaAMesmaConta() {
		for (int i = 0; i < 4; i++) {
			service.solicitar(EMAIL);
			recuarRelogioDoUltimoPedido();
		}
		assertEquals(3, enviados.size(), "o quarto pedido na mesma hora não envia e-mail");
	}

	// ------------------------------------------------------------ conta

	@Test
	void contaDesativadaDepoisDoPedidoNaoRedefineMaisASenha() {
		service.solicitar(EMAIL);
		String codigo = ultimoCodigo();

		usuario.setAtivo(false);
		usuarios.saveAndFlush(usuario);

		assertFalse(service.redefinir(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA));
		assertTrue(senhaAtualEh(SENHA_ANTIGA));
	}

	@Test
	void emailDesconhecidoNaoGeraEmailNemErro() {
		service.solicitar("nao.existe@exemplo.com");
		assertTrue(enviados.isEmpty());
		assertFalse(service.redefinir("nao.existe@exemplo.com", "123456", SENHA_NOVA, SENHA_NOVA));
	}
}
