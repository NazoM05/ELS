package com.example.nazomocambique.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.CpfDeTeste;
import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Telas "Meu perfil" (dados e endereços) e "Admin > Usuários" (editar perfil com duplo clique), como o navegador usa:
 * formulário enviado com token CSRF, erros voltando para a pessoa corrigir e quem não tem permissão sendo barrado.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testes-telas")
@AutoConfigureMockMvc
@Transactional
class PerfilEUsuariosTelaTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	UsuarioRepository usuarioRepository;

	@Autowired
	EnderecoUsuarioRepository enderecoRepository;

	private Usuario cliente;
	private RequestPostProcessor comoCliente;
	private final RequestPostProcessor comoAdmin = user("admin").roles("ADMIN");

	@BeforeEach
	void preparar() {
		Usuario u = new Usuario();
		u.setUsername("cliente-" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Tela");
		u.setRole("ROLE_USUARIO");
		u.setAtivo(true);
		cliente = usuarioRepository.save(u);
		comoCliente = user(cliente.getUsername()).roles("USUARIO");
	}

	private MockHttpServletRequestBuilder novoEndereco(String cep, String tag) {
		return novoEndereco(cep, tag, "Porto Alegre", "RS");
	}

	private MockHttpServletRequestBuilder novoEndereco(String cep, String tag, String cidade, String uf) {
		return post("/perfil/enderecos").with(comoCliente).with(csrf())
				.param("tag", tag).param("cep", cep).param("endereco", "Rua dos Andradas").param("numero", "100")
				.param("bairro", "Centro").param("cidade", cidade).param("uf", uf);
	}

	private Usuario recarregar() {
		return usuarioRepository.findById(cliente.getId()).orElseThrow();
	}

	@Test
	void administracaoDistingueCancelamentoVoluntarioDeDesativacaoAdministrativa() throws Exception {
		cliente.setAtivo(false);
		cliente.setEncerramentoSolicitadoPeloUsuario(true);
		usuarioRepository.save(cliente);
		Usuario desativadoPeloAdmin = new Usuario();
		desativadoPeloAdmin.setUsername("admin-desativou-" + System.nanoTime() + "@teste.com");
		desativadoPeloAdmin.setNome("Conta administrativa");
		desativadoPeloAdmin.setRole("ROLE_USUARIO");
		desativadoPeloAdmin.setAtivo(false);
		desativadoPeloAdmin.setEncerramentoSolicitadoPeloUsuario(false);
		usuarioRepository.save(desativadoPeloAdmin);

		mvc.perform(get("/admin/usuarios").with(comoAdmin))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Inativado por cancelamento")))
				.andExpect(content().string(containsString("Desativado pelo admin")));
	}

	// ================================================================ Meu perfil > Meus endereços

	@Test
	void perfilMostraASecaoMeusEnderecos() throws Exception {
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Meus endereços")))
				.andExpect(content().string(containsString("Você ainda não salvou nenhum endereço.")));
	}

	@Test
	void comTresEnderecosOBotaoDeAdicionarSome() throws Exception {
		for (String cep : new String[] { "90010-000", "90020-000", "90030-000" }) {
			mvc.perform(novoEndereco(cep, ""));
		}
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(content().string(containsString("3 de 3")))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("id=\"tituloFormEndereco\""))));
	}

	// ================================================================ Meu perfil minimalista

	@Test
	void trocaDeSenhaFicaOcultaAteClicarNoBotao() throws Exception {
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("id=\"btnAlterarSenha\"")))
				.andExpect(content().string(matchesPattern("(?s).*id=\"alterar-senha\"[^>]*hidden.*")));
	}

	@Test
	void senhaErradaReabreOPainelDeTrocaDeSenha() throws Exception {
		// Erros de senha voltam por flash; com eles o painel abre sozinho.
		mvc.perform(get("/perfil").with(comoCliente).flashAttr("errosSenha", java.util.Map.of("senhaAtual", "Senha atual incorreta.")))
				.andExpect(content().string(not(matchesPattern("(?s).*id=\"alterar-senha\"[^>]*hidden.*"))))
				.andExpect(content().string(containsString("Senha atual incorreta.")));
	}

	@Test
	void cpfSalvoApareceCinzaESomenteLeitura() throws Exception {
		cliente.setCpf(CpfDeTeste.novo());
		usuarioRepository.save(cliente);

		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(content().string(containsString("campo-min-bloqueado")))
				.andExpect(content().string(matchesPattern("(?s).*id=\"cpf\"[^>]*readonly.*")))
				.andExpect(content().string(containsString("O CPF não pode ser alterado.")));
	}

	@Test
	void semCpfSalvoOCampoContinuaEditavel() throws Exception {
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(content().string(not(containsString("campo-min-bloqueado"))))
				.andExpect(content().string(containsString("Depois de salvo, o CPF não poderá mais ser alterado.")));
	}

	@Test
	void adicionarEnderecoVoltaParaASecaoComMensagem() throws Exception {
		mvc.perform(novoEndereco("90010-000", "CASA"))
				.andExpect(redirectedUrl("/perfil#enderecos"))
				.andExpect(flash().attribute("sucessoEndereco", "Endereço adicionado."));

		assertEquals(1, enderecoRepository.countByUsuarioId(cliente.getId()));
		assertEquals("90010000", recarregar().getCep(), "o primeiro endereço vira o padrão do checkout");
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(content().string(containsString("Rua dos Andradas, 100")))
				.andExpect(content().string(containsString("Padrão")));
	}

	@Test
	void cepErradoVoltaComOFormularioAbertoEOQueFoiDigitado() throws Exception {
		mvc.perform(novoEndereco("9001-00", ""))
				.andExpect(redirectedUrl("/perfil#enderecos"))
				.andExpect(flash().attributeExists("errosEndereco", "formEndereco"));

		assertEquals(0, enderecoRepository.countByUsuarioId(cliente.getId()));
	}

	@Test
	void enderecoDeOutraContaNaoPodeVirarPadraoNemSerExcluido() throws Exception {
		mvc.perform(novoEndereco("90010-000", ""));
		Long id = enderecoRepository.findByUsuarioIdOrderByPadraoDescIdAsc(cliente.getId()).get(0).getId();
		Usuario outro = new Usuario();
		outro.setUsername("outro-" + System.nanoTime() + "@teste.com");
		outro.setRole("ROLE_USUARIO");
		outro.setAtivo(true);
		usuarioRepository.save(outro);
		RequestPostProcessor comoOutro = user(outro.getUsername()).roles("USUARIO");

		mvc.perform(post("/perfil/enderecos/" + id + "/excluir").with(comoOutro).with(csrf()))
				.andExpect(flash().attribute("erroEndereco", "Endereço não encontrado."));
		mvc.perform(post("/perfil/enderecos/" + id + "/padrao").with(comoOutro).with(csrf()))
				.andExpect(flash().attribute("erroEndereco", "Endereço não encontrado."));

		assertTrue(enderecoRepository.findById(id).isPresent());
	}

	@Test
	void definirPadraoEExcluir() throws Exception {
		mvc.perform(novoEndereco("90010-000", ""));
		mvc.perform(novoEndereco("01310-100", "TRABALHO", "São Paulo", "SP"));
		EnderecoUsuario sp = enderecoRepository.findByUsuarioIdOrderByPadraoDescIdAsc(cliente.getId()).stream()
				.filter(e -> "SP".equals(e.getUf())).findFirst().orElseThrow();

		mvc.perform(post("/perfil/enderecos/" + sp.getId() + "/padrao").with(comoCliente).with(csrf()))
				.andExpect(flash().attributeExists("sucessoEndereco"));
		assertEquals("SP", recarregar().getUf());

		mvc.perform(post("/perfil/enderecos/" + sp.getId() + "/excluir").with(comoCliente).with(csrf()))
				.andExpect(flash().attribute("sucessoEndereco", "Endereço excluído."));
		assertEquals("RS", recarregar().getUf(), "o que sobrou virou padrão");
	}

	@Test
	void formularioSemTokenCsrfEBarrado() throws Exception {
		mvc.perform(post("/perfil/enderecos").with(comoCliente).accept(MediaType.TEXT_HTML)
				.param("cep", "90010-000"))
				.andExpect(redirectedUrl("/acesso-negado?motivo=csrf"));
		assertEquals(0, enderecoRepository.countByUsuarioId(cliente.getId()));
	}

	@Test
	void visitanteSemLoginVaiParaOLogin() throws Exception {
		mvc.perform(get("/perfil")).andExpect(redirectedUrl("/login"));
	}

	// ================================================================ Meu perfil > Meus dados

	@Test
	void salvarMeusDados() throws Exception {
		mvc.perform(post("/perfil/dados").with(comoCliente).with(csrf())
				.param("nome", "Cliente Novo Nome").param("email", cliente.getUsername()).param("telefone", "(51) 98888-7777"))
				.andExpect(redirectedUrl("/perfil"))
				.andExpect(flash().attributeExists("sucessoDados"));

		assertEquals("Cliente Novo Nome", recarregar().getNome());
		assertEquals("51988887777", recarregar().getTelefone());
	}

	@Test
	void nomeEmBrancoVoltaParaATelaComOErro() throws Exception {
		mvc.perform(post("/perfil/dados").with(comoCliente).with(csrf())
				.param("nome", " ").param("email", cliente.getUsername()).param("telefone", "51988887777"))
				.andExpect(status().isOk())
				.andExpect(view().name("perfil"))
				.andExpect(model().attributeExists("errosDados"))
				.andExpect(content().string(containsString("Informe seu nome.")));

		assertEquals("Cliente Tela", recarregar().getNome());
	}

	// ================================================================ Admin > Usuários (editar perfil)

	@Test
	void adminVeOFormularioDeEdicaoNaListaDeUsuarios() throws Exception {
		mvc.perform(get("/admin/usuarios").with(comoAdmin))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("id=\"dlgEditarUsuario\"")))
				.andExpect(content().string(containsString("Dê dois cliques em um usuário")));
	}

	@Test
	void adminSalvaOsDadosDeUmCliente() throws Exception {
		String emailNovo = "novo-" + cliente.getUsername(); // guardado antes: a entidade é a mesma da transação do teste
		mvc.perform(post("/admin/usuarios/" + cliente.getId() + "/dados").with(comoAdmin).with(csrf())
				.param("nome", "Nome Pelo Admin").param("email", emailNovo)
				.param("telefone", "(11) 97777-6666").param("cep", "01310-100").param("endereco", "Avenida Paulista")
				.param("numero", "1000").param("bairro", "Bela Vista").param("cidade", "São Paulo").param("uf", "SP"))
				.andExpect(redirectedUrl("/admin/usuarios"))
				.andExpect(flash().attribute("mensagemOk", containsString("atualizados")));

		Usuario u = recarregar();
		assertEquals("Nome Pelo Admin", u.getNome());
		assertEquals(emailNovo, u.getUsername());
		assertEquals("SP", u.getUf());
		assertEquals(1, enderecoRepository.countByUsuarioId(cliente.getId()), "virou o endereço padrão do cliente");
	}

	@Test
	void adminDigitouEmailInvalido_formularioReabreComOErro() throws Exception {
		mvc.perform(post("/admin/usuarios/" + cliente.getId() + "/dados").with(comoAdmin).with(csrf())
				.param("nome", "Nome").param("email", "email-sem-arroba"))
				.andExpect(redirectedUrl("/admin/usuarios"))
				.andExpect(flash().attribute("editarId", cliente.getId()))
				.andExpect(flash().attributeExists("editarErros", "editarForm", "erro"));

		assertEquals(cliente.getUsername(), recarregar().getUsername());
	}

	@Test
	void adminEditandoUsuarioInexistente() throws Exception {
		mvc.perform(post("/admin/usuarios/999999/dados").with(comoAdmin).with(csrf()).param("nome", "X"))
				.andExpect(redirectedUrl("/admin/usuarios"))
				.andExpect(flash().attribute("erro", "Usuário não encontrado."));
	}

	@Test
	void clienteNaoEditaOutrosUsuarios() throws Exception {
		mvc.perform(post("/admin/usuarios/" + cliente.getId() + "/dados").with(comoCliente).with(csrf())
				.param("nome", "Invasor").param("email", cliente.getUsername()))
				.andExpect(status().is4xxClientError());

		assertEquals("Cliente Tela", recarregar().getNome());
	}

	// ================================================================ botão do painel e "voltar" de Meus pedidos

	@Test
	void adminVeOBotaoDoPainel_clienteNao() throws Exception {
		mvc.perform(get("/meus-pedidos").with(comoAdmin))
				.andExpect(content().string(containsString("adm-atalho-painel")));
		mvc.perform(get("/meus-pedidos").with(comoCliente))
				.andExpect(content().string(not(containsString("adm-atalho-painel"))))
				.andExpect(content().string(containsString("Ver produtos")));
	}
	// ================================================================ área perigosa / encerramento da conta

	@Test
	void perfilApresentaAreaPerigosaEExplicaRetencaoDeDados() throws Exception {
		mvc.perform(get("/perfil").with(comoCliente))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Área perigosa")))
				.andExpect(content().string(containsString("Encerrar minha conta")))
				.andExpect(content().string(containsString("obrigações legais/fiscais")))
				.andExpect(content().string(containsString("Política de Privacidade")));
	}

	@Test
	void encerramentoSemConfirmacaoExplicitaNaoInativaConta() throws Exception {
		mvc.perform(post("/perfil/encerrar-conta").with(comoCliente).with(csrf())
				.param("senhaAtual", "Senha123"))
				.andExpect(status().isOk())
				.andExpect(view().name("perfil"))
				.andExpect(model().attributeExists("errosEncerramento"))
				.andExpect(content().string(containsString("Marque a confirmação")));
		assertTrue(recarregar().getAtivo());
	}
}
