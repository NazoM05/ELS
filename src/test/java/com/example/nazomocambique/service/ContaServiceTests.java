package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.nazomocambique.CpfDeTeste;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.ContaService.DadosPerfil;
import com.example.nazomocambique.service.ContaService.ResultadoPerfil;

/**
 * Regras da conta (unitário, sem Spring): criar conta, login, trocar e-mail e senha e salvar o perfil, pelo próprio
 * cliente e pelo administrador. Cada grupo tem o caminho feliz e os erros que a pessoa costuma cometer ao digitar.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContaServiceTests {

	private static final String SENHA = "Senha123";

	@Mock
	private UsuarioRepository usuarioRepository;

	@Mock
	private EnderecoService enderecoService;

	@Mock
	private AnonimizacaoContaService anonimizacao;

	@Mock
	private com.example.nazomocambique.repository.PedidoRepository pedidoRepository;

	private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

	private ContaService conta;
	private Usuario usuario;

	@BeforeEach
	void preparar() {
		conta = new ContaService(usuarioRepository, encoder, enderecoService, anonimizacao, pedidoRepository);
		usuario = new Usuario();
		usuario.setId(10L);
		usuario.setUsername("maria@exemplo.com");
		usuario.setEmail("maria@exemplo.com");
		usuario.setNome("Maria Souza");
		usuario.setSenha(encoder.encode(SENHA));
		usuario.setRole("ROLE_USUARIO");
		usuario.setAtivo(true);
		when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuario));
		when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
			Usuario u = inv.getArgument(0);
			if (u.getId() == null) {
				u.setId(99L);
			}
			return u;
		});
	}

	private static DadosPerfil perfil(String nome, String email, String senhaAtual, String cpf, String nascimento,
			String telefone) {
		return new DadosPerfil(nome, email, senhaAtual, cpf, nascimento, telefone, null, null, null, null, null, null, null);
	}

	private DadosPerfil perfilSemMudanca() {
		return perfil("Maria Souza", "maria@exemplo.com", "", "", "", "");
	}

	// ================================================================ criar conta

	@Nested
	class CriarConta {

		@Test
		void caminhoFeliz_criaClienteAtivoComEmailEmMinusculasESenhaCriptografada() {
			Map<String, String> erros = conta.cadastrar("  João Silva ", "  Joao@Exemplo.COM ", SENHA, SENHA);

			assertTrue(erros.isEmpty(), erros::toString);
			ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
			verify(usuarioRepository).save(salvo.capture());
			Usuario u = salvo.getValue();
			assertEquals("João Silva", u.getNome());
			assertEquals("joao@exemplo.com", u.getUsername());
			assertEquals("joao@exemplo.com", u.getEmail());
			assertEquals("ROLE_USUARIO", u.getRole());
			assertTrue(u.getAtivo());
			assertNotEquals(SENHA, u.getSenha());
			assertTrue(encoder.matches(SENHA, u.getSenha()));
		}

		@Test
		void nomeVazioOuCurtoOuLongo() {
			assertEquals("Informe seu nome.", conta.cadastrar("   ", "a@b.com", SENHA, SENHA).get("nome"));
			assertTrue(conta.cadastrar("A", "a@b.com", SENHA, SENHA).get("nome").contains("entre 2 e 80"));
			assertTrue(conta.cadastrar("A".repeat(81), "a@b.com", SENHA, SENHA).get("nome").contains("entre 2 e 80"));
			verify(usuarioRepository, never()).save(any());
		}

		@Test
		void emailVazioOuSemArrobaOuSemDominio() {
			assertEquals("Informe o e-mail.", conta.cadastrar("João", "", SENHA, SENHA).get("email"));
			assertTrue(conta.cadastrar("João", "joao.exemplo.com", SENHA, SENHA).get("email").contains("e-mail válido"));
			assertTrue(conta.cadastrar("João", "joao@exemplo", SENHA, SENHA).get("email").contains("e-mail válido"));
			assertTrue(conta.cadastrar("João", "jo ao@exemplo.com", SENHA, SENHA).get("email").contains("e-mail válido"));
			verify(usuarioRepository, never()).save(any());
		}

		@Test
		void emailJaCadastrado_mesmoComOutraCaixa() {
			when(usuarioRepository.existsByUsernameIgnoreCase("maria@exemplo.com")).thenReturn(true);

			Map<String, String> erros = conta.cadastrar("Maria", "MARIA@exemplo.com", SENHA, SENHA);

			assertTrue(erros.get("email").contains("já está cadastrado"));
			verify(usuarioRepository, never()).save(any());
		}

		@Test
		void senhaFraca_curtaSemNumeroOuSemLetra() {
			assertTrue(conta.cadastrar("João", "j@e.com", "Ab1", "Ab1").get("senha").contains("8 a 64"));
			assertTrue(conta.cadastrar("João", "j@e.com", "SomenteLetras", "SomenteLetras").get("senha").contains("letra e um número"));
			assertTrue(conta.cadastrar("João", "j@e.com", "12345678", "12345678").get("senha").contains("letra e um número"));
			assertEquals("Informe a senha.", conta.cadastrar("João", "j@e.com", "", "").get("senha"));
		}

		@Test
		void confirmacaoDiferenteOuEmBranco() {
			assertEquals("As senhas não coincidem.", conta.cadastrar("João", "j@e.com", SENHA, "Senha124").get("confirmarSenha"));
			assertEquals("Repita a senha para confirmar.", conta.cadastrar("João", "j@e.com", SENHA, "").get("confirmarSenha"));
		}

		@Test
		void variosErrosDeUmaVez_voltamTodosJuntos() {
			Map<String, String> erros = conta.cadastrar("", "x", "1", "");
			// a confirmação só é comparada quando a senha é válida; em branco ela já dá erro
			assertTrue(erros.keySet().containsAll(java.util.List.of("nome", "email", "senha", "confirmarSenha")), erros::toString);
		}

		@Test
		void duasPessoasComOMesmoEmailAoMesmoTempo_viraMensagemDeEmailEmUso() {
			when(usuarioRepository.save(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("username"));

			assertTrue(conta.cadastrar("João", "j@e.com", SENHA, SENHA).get("email").contains("já está cadastrado"));
		}
	}

	// ================================================================ login

	@Nested
	class Login {

		@Test
		void encontraPeloEmailMesmoDigitadoComMaiusculas() {
			when(usuarioRepository.findByUsername("Maria@Exemplo.com")).thenReturn(Optional.empty());
			when(usuarioRepository.findByUsername("maria@exemplo.com")).thenReturn(Optional.of(usuario));

			assertEquals("maria@exemplo.com", conta.loadUserByUsername("Maria@Exemplo.com").getUsername());
		}

		@Test
		void emailInexistente() {
			when(usuarioRepository.findByUsername(anyString())).thenReturn(Optional.empty());

			assertThrows(UsernameNotFoundException.class, () -> conta.loadUserByUsername("ninguem@exemplo.com"));
		}

		@Test
		void contaDesativadaNaoPodeEntrar() {
			usuario.setAtivo(false);
			when(usuarioRepository.findByUsername("maria@exemplo.com")).thenReturn(Optional.of(usuario));

			assertFalse(conta.loadUserByUsername("maria@exemplo.com").isEnabled());
		}
	}

	// ================================================================ trocar e-mail e senha

	@Nested
	class TrocarEmail {

		@Test
		void caminhoFeliz() {
			Map<String, String> erros = conta.alterarEmail(10L, SENHA, " Nova@Exemplo.com ");

			assertTrue(erros.isEmpty(), erros::toString);
			assertEquals("nova@exemplo.com", usuario.getUsername());
		}

		@Test
		void senhaAtualErrada() {
			assertEquals("Senha atual incorreta.", conta.alterarEmail(10L, "errada", "nova@exemplo.com").get("senhaAtual"));
			assertEquals("maria@exemplo.com", usuario.getUsername());
		}

		@Test
		void mesmoEmailDeAgora() {
			assertTrue(conta.alterarEmail(10L, SENHA, "MARIA@exemplo.com").get("novoEmail").contains("já é o e-mail"));
		}

		@Test
		void emailDeOutraConta() {
			when(usuarioRepository.existsByUsernameIgnoreCaseAndIdNot("outra@exemplo.com", 10L)).thenReturn(true);

			assertTrue(conta.alterarEmail(10L, SENHA, "outra@exemplo.com").get("novoEmail").contains("já está cadastrado"));
		}

		@Test
		void emailInvalido() {
			assertTrue(conta.alterarEmail(10L, SENHA, "sem-arroba").get("novoEmail").contains("e-mail válido"));
		}
	}

	@Nested
	class TrocarSenha {

		@Test
		void caminhoFeliz_novaSenhaPassaAValer() {
			Map<String, String> erros = conta.alterarSenha(10L, SENHA, "NovaSenha9", "NovaSenha9");

			assertTrue(erros.isEmpty(), erros::toString);
			assertTrue(encoder.matches("NovaSenha9", usuario.getSenha()));
		}

		@Test
		void senhaAtualErrada() {
			assertEquals("Senha atual incorreta.", conta.alterarSenha(10L, "errada", "NovaSenha9", "NovaSenha9").get("senhaAtual"));
			assertTrue(encoder.matches(SENHA, usuario.getSenha()));
		}

		@Test
		void novaIgualAAtual() {
			assertTrue(conta.alterarSenha(10L, SENHA, SENHA, SENHA).get("novaSenha").contains("diferente da senha atual"));
		}

		@Test
		void novaFracaOuConfirmacaoDiferente() {
			assertTrue(conta.alterarSenha(10L, SENHA, "curta1", "curta1").get("novaSenha").contains("8 a 64"));
			assertEquals("As senhas não coincidem.", conta.alterarSenha(10L, SENHA, "NovaSenha9", "NovaSenha8").get("confirmarNovaSenha"));
		}
	}

	// ================================================================ perfil (o próprio cliente)

	@Nested
	class PerfilDoCliente {

		@Test
		void caminhoFeliz_salvaDadosSoComNumerosNoTelefone() {
			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil(" Maria S. Souza ", "maria@exemplo.com", "", "", "1990-05-20",
					"(51) 99999-1234"));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertFalse(r.emailAlterado());
			assertEquals("Maria S. Souza", usuario.getNome());
			assertEquals("51999991234", usuario.getTelefone());
			assertEquals(LocalDate.of(1990, 5, 20), usuario.getDataNascimento());
		}

		@Test
		void telaDoPerfilNaoMexeNoEndereco() {
			usuario.setCep("90010000");
			usuario.setEndereco("Rua dos Andradas");

			conta.atualizarPerfil(10L, perfilSemMudanca());

			assertEquals("90010000", usuario.getCep());
			assertEquals("Rua dos Andradas", usuario.getEndereco());
			verify(enderecoService, never()).atualizarPadraoPeloUsuario(any());
		}

		@Test
		void nomeEmBranco() {
			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("  ", "maria@exemplo.com", "", "", "", ""));
			assertEquals("Informe seu nome.", r.erros().get("nome"));
			assertEquals("Maria Souza", usuario.getNome());
		}

		@Test
		void trocarEmailSemSenhaOuComSenhaErrada() {
			ResultadoPerfil semSenha = conta.atualizarPerfil(10L, perfil("Maria", "nova@exemplo.com", "", "", "", ""));
			assertTrue(semSenha.erros().get("senhaAtual").contains("senha atual"));

			ResultadoPerfil senhaErrada = conta.atualizarPerfil(10L, perfil("Maria", "nova@exemplo.com", "errada", "", "", ""));
			assertTrue(senhaErrada.erros().containsKey("senhaAtual"));
			assertEquals("maria@exemplo.com", usuario.getUsername());
		}

		@Test
		void trocarEmailComSenhaCerta() {
			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("Maria", "Nova@Exemplo.com", SENHA, "", "", ""));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertTrue(r.emailAlterado());
			assertEquals("nova@exemplo.com", usuario.getUsername());
		}

		@Test
		void emailDeOutraConta() {
			when(usuarioRepository.existsByUsernameIgnoreCaseAndIdNot("outra@exemplo.com", 10L)).thenReturn(true);

			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("Maria", "outra@exemplo.com", SENHA, "", "", ""));
			assertTrue(r.erros().get("email").contains("já está cadastrado"));
		}

		@Test
		void contaAntigaComLoginQueNaoEEmail_podeSalvarORestoDoPerfil() {
			usuario.setUsername("admin");

			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("Administrador", "admin", "", "", "", ""));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertEquals("Administrador", usuario.getNome());
		}

		@Test
		void cpfInformadoPelaPrimeiraVez() {
			String cpf = CpfDeTeste.novo();

			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", CpfDeTeste.comMascara(cpf), "", ""));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertEquals(cpf, usuario.getCpf());
		}

		@Test
		void cpfComDigitoErradoOuRepetido() {
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "529.982.247-24", "", ""))
					.erros().get("cpf").contains("CPF inválido"));
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "111.111.111-11", "", ""))
					.erros().get("cpf").contains("CPF inválido"));
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "123", "", ""))
					.erros().get("cpf").contains("CPF inválido"));
			assertNull(usuario.getCpf());
		}

		@Test
		void cpfDeOutraConta() {
			String cpf = CpfDeTeste.novo();
			when(usuarioRepository.existsByCpfAndIdNot(cpf, 10L)).thenReturn(true);

			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", cpf, "", ""))
					.erros().get("cpf").contains("já está cadastrado"));
		}

		@Test
		void cpfJaInformadoNaoMudaMaisPelaTelaDoCliente() {
			String atual = CpfDeTeste.novo();
			usuario.setCpf(atual);

			ResultadoPerfil r = conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", CpfDeTeste.novo(), "", ""));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertEquals(atual, usuario.getCpf());
		}

		@Test
		void dataDeNascimentoNoFuturoAntigaDemaisOuInvalida() {
			String amanha = LocalDate.now().plusDays(1).toString();
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "", amanha, "")).erros().containsKey("dataNascimento"));
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "", "1850-01-01", "")).erros().containsKey("dataNascimento"));
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "", "20/05/1990", "")).erros().containsKey("dataNascimento"));
		}

		@Test
		void telefoneSemDddOuComposDigitosDemais() {
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "", "", "99999-1234")).erros().get("telefone").contains("DDD"));
			assertTrue(conta.atualizarPerfil(10L, perfil("Maria", "maria@exemplo.com", "", "", "", "(51) 99999-12345")).erros().containsKey("telefone"));
		}

		@Test
		void camposOpcionaisEmBrancoLimpamOValor() {
			usuario.setTelefone("51999991234");
			usuario.setDataNascimento(LocalDate.of(1990, 1, 1));

			conta.atualizarPerfil(10L, perfilSemMudanca());

			assertNull(usuario.getTelefone());
			assertNull(usuario.getDataNascimento());
		}

		@Test
		void comErroNadaEGravado() {
			conta.atualizarPerfil(10L, perfil("", "maria@exemplo.com", "", "", "", "(51) 99999-1234"));

			verify(usuarioRepository, never()).save(any());
			assertNull(usuario.getTelefone());
		}
	}

	// ================================================================ perfil (pelo administrador)

	@Nested
	class PerfilPeloAdmin {

		private DadosPerfil comEndereco(String email, String cpf, String cep, String rua, String uf) {
			return new DadosPerfil("Maria Souza", email, null, cpf, "", "(51) 98888-7777", cep, rua, "100", "", "Centro",
					"Porto Alegre", uf);
		}

		@Test
		void trocaEmailSemPrecisarDaSenhaDaPessoa() {
			ResultadoPerfil r = conta.atualizarPerfilPeloAdmin(10L, comEndereco("nova@exemplo.com", "", "", "", ""));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertTrue(r.emailAlterado());
			assertEquals("nova@exemplo.com", usuario.getUsername());
		}

		@Test
		void corrigeCpfJaInformado_eVazioMantemOAtual() {
			String antigo = CpfDeTeste.novo();
			String novo = CpfDeTeste.novo();
			usuario.setCpf(antigo);

			assertTrue(conta.atualizarPerfilPeloAdmin(10L, comEndereco("maria@exemplo.com", novo, "", "", "")).erros().isEmpty());
			assertEquals(novo, usuario.getCpf());

			assertTrue(conta.atualizarPerfilPeloAdmin(10L, comEndereco("maria@exemplo.com", "", "", "", "")).erros().isEmpty());
			assertEquals(novo, usuario.getCpf());
		}

		@Test
		void enderecoEditadoVaiParaOEnderecoPadrao() {
			ResultadoPerfil r = conta.atualizarPerfilPeloAdmin(10L, comEndereco("maria@exemplo.com", "", "90010-000", "Rua dos Andradas", "rs"));

			assertTrue(r.erros().isEmpty(), r.erros()::toString);
			assertEquals("90010000", usuario.getCep());
			assertEquals("RS", usuario.getUf());
			verify(enderecoService).atualizarPadraoPeloUsuario(usuario);
		}

		@Test
		void cepComMenosDigitosOuUfInexistente() {
			ResultadoPerfil r = conta.atualizarPerfilPeloAdmin(10L, comEndereco("maria@exemplo.com", "", "9001-000", "Rua", "XX"));

			assertTrue(r.erros().get("cep").contains("8 números"));
			assertTrue(r.erros().get("uf").contains("estado válido"));
			verify(enderecoService, never()).atualizarPadraoPeloUsuario(any());
		}

		@Test
		void usuarioInexistente() {
			when(usuarioRepository.findById(anyLong())).thenReturn(Optional.empty());

			assertThrows(IllegalArgumentException.class, () -> conta.atualizarPerfilPeloAdmin(777L, comEndereco("a@b.com", "", "", "", "")));
		}
	}

	// ================================================================ salvar (cadastro pelo sistema)

	@Test
	void salvar_semPerfilViraCliente_eSenhaEmBrancoMantemASenhaAntiga() {
		Usuario novo = new Usuario();
		novo.setUsername("novo@exemplo.com");
		novo.setSenha(SENHA);
		conta.salvar(novo);
		assertEquals("ROLE_USUARIO", novo.getRole());
		assertTrue(encoder.matches(SENHA, novo.getSenha()));

		String hashAntigo = usuario.getSenha();
		Usuario edicao = new Usuario();
		edicao.setId(10L);
		edicao.setUsername("maria@exemplo.com");
		edicao.setSenha("   ");
		edicao.setRole("ROLE_USUARIO");
		conta.salvar(edicao);
		assertEquals(hashAntigo, edicao.getSenha());
		verify(usuarioRepository, never()).existsByCpfAndIdNot(anyString(), eq(10L));
	}
	// ================================================================ encerramento voluntário da conta

	@Test
	void pedidoEntregueAgoraEntraNoAvisoDePrazoDeTrocaEPedidoAntigoNao() {
		com.example.nazomocambique.model.Pedido recente = new com.example.nazomocambique.model.Pedido();
		recente.setCodigo("EL-RECENTE");
		recente.registrarAlteracao(com.example.nazomocambique.model.StatusPedido.ENVIADO,
				com.example.nazomocambique.model.StatusPedido.ENTREGUE, false, null, null, "Equipe", null, null);
		com.example.nazomocambique.model.Pedido antigo = new com.example.nazomocambique.model.Pedido();
		antigo.setCodigo("EL-ANTIGO");
		antigo.registrarAlteracao(com.example.nazomocambique.model.StatusPedido.ENVIADO,
				com.example.nazomocambique.model.StatusPedido.ENTREGUE, false, null, null, "Equipe", null, null);
		antigo.getHistorico().get(0).setCriadoEm(java.time.LocalDateTime.now().minusDays(120));
		when(pedidoRepository.findByUsuarioIdAndStatusOrderByIdAsc(10L, com.example.nazomocambique.model.StatusPedido.ENTREGUE))
				.thenReturn(java.util.List.of(recente, antigo));

		assertEquals(java.util.List.of("EL-RECENTE"), conta.pedidosNoPrazoDeTroca(10L));
	}

	@Test
	void encerramentoBloqueadoComTrocaAbertaEmPedidoJaEntregue() {
		when(pedidoRepository.codigosComDevolucaoEmAndamento(eq(10L), any())).thenReturn(java.util.List.of("EL-261201-TR0C"));

		Map<String, String> erros = conta.encerrarConta(10L, SENHA);

		assertTrue(erros.get("pedidos").contains("EL-261201-TR0C"), erros::toString);
		assertTrue(usuario.getAtivo());
		verify(anonimizacao, never()).anonimizarDadosDispensaveis(usuario);
	}

	@Test
	void encerramentoBloqueadoComPedidoEmAndamentoNaoTocaNaConta() {
		com.example.nazomocambique.model.Pedido emAndamento = new com.example.nazomocambique.model.Pedido();
		emAndamento.setCodigo("EL-261213-AB12");
		when(pedidoRepository.findByUsuarioIdAndStatusNotInOrderByIdAsc(eq(10L), any())).thenReturn(java.util.List.of(emAndamento));

		Map<String, String> erros = conta.encerrarConta(10L, SENHA);

		assertTrue(erros.get("pedidos").contains("EL-261213-AB12"), erros::toString);
		assertTrue(usuario.getAtivo());
		assertFalse(usuario.isEncerramentoSolicitadoPeloUsuario());
		assertNull(usuario.getDadosAnonimizadosEm());
		verify(anonimizacao, never()).anonimizarDadosDispensaveis(usuario);
		verify(usuarioRepository, never()).save(usuario);
	}

	@Test
	void encerramentoComSenhaCorretaInativaContaERegistraSolicitacao() {
		Map<String, String> erros = conta.encerrarConta(10L, SENHA);
		assertTrue(erros.isEmpty(), erros::toString);
		assertFalse(usuario.getAtivo());
		assertTrue(usuario.isEncerramentoSolicitadoPeloUsuario());
		assertTrue(usuario.getDataInativacao() != null);
		assertTrue(usuario.getDadosAnonimizadosEm() != null);
		verify(anonimizacao).anonimizarDadosDispensaveis(usuario);
		verify(usuarioRepository).save(usuario);
	}

	@Test
	void encerramentoComSenhaIncorretaNaoAlteraConta() {
		Map<String, String> erros = conta.encerrarConta(10L, "senha-errada");
		assertTrue(erros.containsKey("senhaAtual"));
		assertTrue(usuario.getAtivo());
		assertFalse(usuario.isEncerramentoSolicitadoPeloUsuario());
		verify(anonimizacao, never()).anonimizarDadosDispensaveis(usuario);
		verify(usuarioRepository, never()).save(usuario);
	}

	@Test
	void encerramentoNaoPodeSerSolicitadoPorAdministradorOuSeparador() {
		usuario.setRole("ROLE_ADMIN");
		Map<String, String> erros = conta.encerrarConta(10L, SENHA);
		assertTrue(erros.containsKey("geral"));
		assertTrue(usuario.getAtivo());
		verify(usuarioRepository, never()).save(usuario);
	}
}
