package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.EnderecoService.DadosEndereco;

/**
 * "Meus endereços" (issue #93): vários endereços, etiqueta Casa/Trabalho única por conta, um endereço padrão e o
 * padrão copiado para o usuário (é o que o checkout usa). Com banco H2, porque as regras dependem das consultas.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testes-unitarios")
@Transactional
class EnderecoServiceTests {

	@Autowired
	private EnderecoService enderecos;

	@Autowired
	private UsuarioRepository usuarioRepository;

	private Long usuarioId;

	@BeforeEach
	void preparar() {
		Usuario u = new Usuario();
		u.setUsername("enderecos-" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Endereços");
		u.setRole("ROLE_USUARIO");
		u.setAtivo(true);
		usuarioId = usuarioRepository.save(u).getId();
	}

	private static DadosEndereco poa(String tag) {
		return new DadosEndereco(tag, "90010-000", "Rua dos Andradas", "100", "Apto 302", "Centro", "Porto Alegre", "rs");
	}

	private static DadosEndereco sp(String tag) {
		return new DadosEndereco(tag, "01310100", "Avenida Paulista", "1000", "", "Bela Vista", "São Paulo", "SP");
	}

	private static DadosEndereco rio(String tag) {
		return new DadosEndereco(tag, "20040-020", "Rua da Assembleia", "10", null, "Centro", "Rio de Janeiro", "RJ");
	}

	private List<EnderecoUsuario> lista() {
		return enderecos.listar(usuarioId);
	}

	private EnderecoUsuario porUf(String uf) {
		return lista().stream().filter(e -> uf.equals(e.getUf())).findFirst().orElseThrow();
	}

	private Usuario usuario() {
		return usuarioRepository.findById(usuarioId).orElseThrow();
	}

	// ---------------------------------------------------------------- caminho feliz

	@Test
	void salvarDoCheckoutGuardaUmaVezSo() {
		com.example.nazomocambique.model.DadosEntrega d = new com.example.nazomocambique.model.DadosEntrega();
		d.setCep("90010-000"); d.setEndereco("Rua dos Andradas"); d.setNumero("100"); d.setComplemento("Apto 302");
		d.setBairro("Centro"); d.setCidade("Porto Alegre"); d.setUf("RS");

		assertTrue(enderecos.salvarDoCheckout(usuarioId, d));
		assertFalse(enderecos.salvarDoCheckout(usuarioId, d)); // mesmo CEP, número e complemento: não duplica
		assertEquals(1, enderecos.listar(usuarioId).size());
		assertTrue(enderecos.listar(usuarioId).get(0).isPadrao()); // primeiro endereço vira o padrão

		d.setNumero("200");
		assertTrue(enderecos.salvarDoCheckout(usuarioId, d));
		assertEquals(2, enderecos.listar(usuarioId).size());
	}

	@Test
	void salvarDoCheckoutComDadosInvalidosNaoFalha() {
		com.example.nazomocambique.model.DadosEntrega d = new com.example.nazomocambique.model.DadosEntrega();
		d.setCep("123");
		assertFalse(enderecos.salvarDoCheckout(usuarioId, d));
		assertTrue(enderecos.listar(usuarioId).isEmpty());
	}

	@Test
	void primeiroEnderecoJaNascePadrao_eVaiParaOUsuario() {
		Map<String, String> erros = enderecos.salvar(usuarioId, null, poa("CASA"), false);

		assertTrue(erros.isEmpty(), erros::toString);
		EnderecoUsuario e = lista().get(0);
		assertTrue(e.isPadrao());
		assertEquals("CASA", e.getTag());
		assertEquals("Casa", e.getRotuloTag());
		assertEquals("90010000", e.getCep(), "CEP guardado só com números");
		assertEquals("RS", e.getUf(), "UF em maiúsculas");
		Usuario u = usuario();
		assertEquals("90010000", u.getCep());
		assertEquals("Rua dos Andradas", u.getEndereco());
		assertEquals("Apto 302", u.getComplemento());
	}

	@Test
	void segundoEnderecoNaoTiraOPadrao_aMenosQueAPessoaMarque() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), false);
		assertTrue(porUf("RS").isPadrao());
		assertFalse(porUf("SP").isPadrao());

		enderecos.salvar(usuarioId, null, rio(""), true);
		assertTrue(porUf("RJ").isPadrao());
		assertFalse(porUf("RS").isPadrao());
		assertEquals(1, lista().stream().filter(EnderecoUsuario::isPadrao).count(), "só um padrão");
		assertEquals("RJ", usuario().getUf());
	}

	@Test
	void listaVemComOPadraoPrimeiro() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), true);

		assertEquals("SP", lista().get(0).getUf());
	}

	@Test
	void definirComoPadrao() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), false);

		assertTrue(enderecos.definirPadrao(usuarioId, porUf("SP").getId()));

		assertTrue(porUf("SP").isPadrao());
		assertFalse(porUf("RS").isPadrao());
		assertEquals("01310100", usuario().getCep());
	}

	@Test
	void editarEnderecoPadraoAtualizaOUsuario() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		Long id = porUf("RS").getId();

		Map<String, String> erros = enderecos.salvar(usuarioId, id,
				new DadosEndereco("", "90010-000", "Rua dos Andradas", "200", "", "Centro", "Porto Alegre", "RS"), false);

		assertTrue(erros.isEmpty(), erros::toString);
		assertEquals("200", usuario().getNumero());
		assertNull(usuario().getComplemento(), "complemento apagado na edição");
		assertTrue(porUf("RS").isPadrao(), "editar o padrão sem marcar a caixa não tira o padrão");
	}

	// ---------------------------------------------------------------- etiquetas

	@Test
	void etiquetaUsadaPorOutroEnderecoMudaDeEndereco() {
		enderecos.salvar(usuarioId, null, poa("CASA"), false);
		enderecos.salvar(usuarioId, null, sp("TRABALHO"), false);

		enderecos.salvar(usuarioId, null, rio("casa"), false);

		assertNull(porUf("RS").getTag(), "Casa saiu do endereço antigo");
		assertEquals("CASA", porUf("RJ").getTag());
		assertEquals("TRABALHO", porUf("SP").getTag());
		assertEquals(1, lista().stream().filter(e -> "CASA".equals(e.getTag())).count());
	}

	@Test
	void reSalvarOMesmoEnderecoComAMesmaEtiquetaNaoATira() {
		enderecos.salvar(usuarioId, null, poa("CASA"), false);
		Long id = porUf("RS").getId();

		enderecos.salvar(usuarioId, id, poa("CASA"), false);

		assertEquals("CASA", porUf("RS").getTag());
	}

	@Test
	void etiquetaInexistente() {
		Map<String, String> erros = enderecos.salvar(usuarioId, null, poa("PRAIA"), false);
		assertTrue(erros.containsKey("tag"));
		assertTrue(lista().isEmpty());
	}

	// ---------------------------------------------------------------- excluir

	@Test
	void excluirOPadraoPassaOPostoParaOMaisAntigo() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), false);
		enderecos.salvar(usuarioId, null, rio(""), true);

		assertTrue(enderecos.excluir(usuarioId, porUf("RJ").getId()));

		assertEquals(2, lista().size());
		assertTrue(porUf("RS").isPadrao());
		assertEquals("RS", usuario().getUf());
	}

	@Test
	void excluirOUltimoLimpaOEnderecoDoUsuario() {
		enderecos.salvar(usuarioId, null, poa(""), false);

		enderecos.excluir(usuarioId, porUf("RS").getId());

		assertTrue(lista().isEmpty());
		assertNull(usuario().getCep());
		assertNull(usuario().getEndereco());
		assertNull(usuario().getUf());
	}

	@Test
	void excluirUmQueNaoEPadraoNaoMexeNoUsuario() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), false);

		enderecos.excluir(usuarioId, porUf("SP").getId());

		assertEquals("RS", usuario().getUf());
	}

	// ---------------------------------------------------------------- erros de digitação

	@Test
	void cepIncompletoOuVazio() {
		assertTrue(enderecos.salvar(usuarioId, null, new DadosEndereco("", "9001-000", "Rua", "1", "", "Centro", "Poa", "RS"), false)
				.get("cep").contains("8 números"));
		assertTrue(enderecos.salvar(usuarioId, null, new DadosEndereco("", "", "Rua", "1", "", "Centro", "Poa", "RS"), false)
				.containsKey("cep"));
	}

	@Test
	void camposObrigatoriosEmBranco() {
		Map<String, String> erros = enderecos.salvar(usuarioId, null,
				new DadosEndereco("", "90010-000", "  ", "", "", "", "", ""), false);

		assertEquals("Informe a rua ou avenida.", erros.get("endereco"));
		assertEquals("Informe o número (ou s/n).", erros.get("numero"));
		assertEquals("Informe o bairro.", erros.get("bairro"));
		assertEquals("Informe a cidade.", erros.get("cidade"));
		assertEquals("Escolha o estado.", erros.get("uf"));
		assertTrue(lista().isEmpty(), "nada é gravado com erro");
	}

	@Test
	void textosLongosDemais() {
		Map<String, String> erros = enderecos.salvar(usuarioId, null, new DadosEndereco("", "90010-000", "R".repeat(151),
				"1".repeat(21), "C".repeat(61), "B".repeat(81), "C".repeat(81), "RS"), false);

		assertTrue(erros.keySet().containsAll(List.of("endereco", "numero", "complemento", "bairro", "cidade")), erros::toString);
	}

	@Test
	void ufInexistente() {
		assertEquals("Escolha o estado.", enderecos.salvar(usuarioId, null,
				new DadosEndereco("", "90010-000", "Rua", "1", "", "Centro", "Poa", "XX"), false).get("uf"));
	}

	@Test
	void limiteDeEnderecos() {
		for (int i = 0; i < EnderecoService.LIMITE; i++) {
			assertTrue(enderecos.salvar(usuarioId, null, new DadosEndereco("", "90010-000", "Rua dos Andradas",
					String.valueOf(100 + i), "", "Centro", "Porto Alegre", "RS"), false).isEmpty());
		}

		Map<String, String> erros = enderecos.salvar(usuarioId, null, sp(""), false);

		assertTrue(erros.get("geral").contains("limite"));
		assertEquals(EnderecoService.LIMITE, lista().size());
	}

	// ---------------------------------------------------------------- segurança: endereço de outra conta

	@Test
	void naoMexeNoEnderecoDeOutraConta() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		Long idAlheio = porUf("RS").getId();
		Usuario outro = new Usuario();
		outro.setUsername("intruso-" + System.nanoTime() + "@teste.com");
		outro.setRole("ROLE_USUARIO");
		outro.setAtivo(true);
		Long outroId = usuarioRepository.save(outro).getId();

		assertFalse(enderecos.definirPadrao(outroId, idAlheio));
		assertFalse(enderecos.excluir(outroId, idAlheio));
		assertTrue(enderecos.salvar(outroId, idAlheio, sp(""), false).containsKey("geral"));
		assertEquals("RS", porUf("RS").getUf(), "endereço continua igual");
		assertEquals(1, lista().size());
	}

	// ---------------------------------------------------------------- edição pelo admin

	@Test
	void adminEditouOEnderecoDoUsuario_semEnderecosCriaOPrimeiro() {
		Usuario u = usuario();
		u.setCep("90010000");
		u.setEndereco("Rua dos Andradas");
		u.setNumero("100");
		u.setBairro("Centro");
		u.setCidade("Porto Alegre");
		u.setUf("RS");
		usuarioRepository.save(u);

		enderecos.atualizarPadraoPeloUsuario(u);

		assertEquals(1, lista().size());
		assertTrue(lista().get(0).isPadrao());
		assertEquals("Rua dos Andradas", lista().get(0).getEndereco());
	}

	@Test
	void adminEditouOEnderecoDoUsuario_atualizaOPadraoExistente() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		enderecos.salvar(usuarioId, null, sp(""), false);
		Usuario u = usuario();
		u.setNumero("555");

		enderecos.atualizarPadraoPeloUsuario(u);

		assertEquals("555", porUf("RS").getNumero());
		assertEquals("1000", porUf("SP").getNumero());
	}

	@Test
	void linhasDeExibicao() {
		enderecos.salvar(usuarioId, null, poa(""), false);
		EnderecoUsuario e = lista().get(0);

		assertEquals("Rua dos Andradas, 100 - Apto 302", e.getLinha1());
		assertEquals("Centro · Porto Alegre/RS · CEP 90010-000", e.getLinha2());
		assertEquals("90010-000", e.getCepFormatado());
	}

	@Test
	void naoSalvaEnderecoRepetido() {
		assertTrue(enderecos.salvar(usuarioId, null, poa(null), false).isEmpty());
		// Mesmo CEP (com outra máscara), número e complemento (outra caixa): é o mesmo endereço
		Map<String, String> erros = enderecos.salvar(usuarioId, null, new DadosEndereco(null, "90010000",
				"Rua dos Andradas", " 100 ", "APTO 302", "Centro", "Porto Alegre", "RS"), false);
		assertEquals("Você já tem esse endereço salvo.", erros.get("geral"));
		assertEquals(1, lista().size());

		// Editar o próprio endereço sem mudar nada continua permitido; virar cópia de outro, não
		Long poaId = lista().get(0).getId();
		assertTrue(enderecos.salvar(usuarioId, poaId, poa("CASA"), false).isEmpty());
		assertTrue(enderecos.salvar(usuarioId, null, sp(null), false).isEmpty());
		Long spId = porUf("SP").getId();
		assertEquals("Você já tem esse endereço salvo.", enderecos.salvar(usuarioId, spId, poa(null), false).get("geral"));
		assertEquals(2, lista().size());
	}
}
