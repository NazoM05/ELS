package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;

import com.example.nazomocambique.config.AsaasProperties;
import com.example.nazomocambique.model.CartaoSalvo;
import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Carteira de cartões: guarda só o token, um padrão por conta, limite, dono (gateway falso, sem internet). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cartao-salvo-service")
class CartaoSalvoServiceTests {

	@Autowired
	private CartaoSalvoRepository cartoes;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private PlatformTransactionManager transactionManager;

	private GatewayFalso gateway;
	private CartaoSalvoService servico;
	private Long usuarioId;

	/** Gateway sem internet: devolve um token por chamada e conta quantas vezes foi chamado. */
	private static class GatewayFalso implements GatewayPagamento {
		int tokenizacoes;
		boolean recusar;
		Long ultimoUsuario;
		/** Simula o Asaas devolvendo um token que já existe (mesmo cartão tokenizado de novo). */
		String tokenFixo;

		@Override
		public Pix criarPix(SolicitacaoPix solicitacao) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Optional<Pagamento> consultar(String paymentId) {
			return Optional.empty();
		}

		@Override
		public CartaoTokenizado tokenizarCartao(SolicitacaoTokenizacao s) {
			tokenizacoes++;
			ultimoUsuario = s.usuarioId();
			if (recusar) {
				throw new CartaoRecusadoException("Cartão não aprovado (teste).");
			}
			String numero = s.cartao().numero();
			return new CartaoTokenizado(tokenFixo != null ? tokenFixo : "tok_" + numero, s.cartao().bandeira(),
					numero.substring(numero.length() - 4));
		}
	}

	@BeforeEach
	void preparar() {
		gateway = new GatewayFalso();
		servico = servicoCom(true);
		usuarioId = novoUsuario(true);
	}

	private CartaoSalvoService servicoCom(boolean asaasLigado) {
		AsaasProperties props = new AsaasProperties(asaasLigado, null, "TOKEN", "01234567890123456789012345678901", 60, null);
		return new CartaoSalvoService(cartoes, usuarios, gateway, props, transactionManager);
	}

	private Long novoUsuario(boolean perfilCompleto) {
		Usuario u = new Usuario();
		u.setUsername("cartao" + System.nanoTime() + "@teste.com");
		u.setNome("Cliente Cartao");
		u.setRole("ROLE_USUARIO");
		if (perfilCompleto) {
			u.setCpf(cpfValidoNovo());
			u.setTelefone("(51) 99999-9999");
			u.setCep("90000-000");
			u.setEndereco("Rua A");
			u.setNumero("1");
		}
		return usuarios.save(u).getId();
	}

	/** CPF válido e único por chamada (o CPF é único por conta). */
	private static String cpfValidoNovo() {
		long semente = System.nanoTime();
		int[] d = new int[11];
		for (int i = 0; i < 9; i++) {
			d[i] = (int) (semente % 10);
			semente /= 10;
		}
		d[0] = (d[0] + 1) % 10;
		d[1] = d[0] == d[1] ? (d[1] + 3) % 10 : d[1];
		int soma = 0;
		for (int i = 0; i < 9; i++) soma += d[i] * (10 - i);
		d[9] = (soma * 10 % 11) % 10;
		soma = 0;
		for (int i = 0; i < 10; i++) soma += d[i] * (11 - i);
		d[10] = (soma * 10 % 11) % 10;
		StringBuilder sb = new StringBuilder();
		for (int x : d) sb.append(x);
		return sb.toString();
	}

	/** Números de teste que passam no algoritmo de Luhn (os 4 últimos dígitos mudam). */
	private static DadosCartao visa() { return DadosCartao.deFormulario("Cliente Cartao", "4111 1111 1111 1111", "12/99", "123"); }
	private static DadosCartao master() { return DadosCartao.deFormulario("Cliente Cartao", "5555 5555 5555 4444", "11/99", "123"); }

	@Test
	void primeiroCartaoViraPadraoEGuardaSoOTokenEOsQuatroUltimosDigitos() {
		CartaoSalvo c = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");

		assertTrue(c.isPadrao());
		assertEquals("Visa", c.getBandeira());
		assertEquals("1111", c.getFinalCartao());
		assertEquals("12/99", c.getValidadeTexto());
		assertFalse(c.isVencido());
		assertEquals(usuarioId, gateway.ultimoUsuario);
		// Nem a lista nem o toString podem expor número completo ou token
		assertFalse(c.toString().contains("4111111111111111"));
		assertFalse(c.toString().contains(c.getAsaasToken()));
	}

	@Test
	void tokenRepetidoNaMesmaContaViraMensagemEEmOutraContaFunciona() {
		CartaoSalvo primeiro = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		gateway.tokenFixo = primeiro.getAsaasToken();

		CartaoSalvoException mesmaConta = assertThrows(CartaoSalvoException.class,
				() -> servico.adicionar(usuarioId, visa(), false, "200.10.10.10"));
		assertTrue(mesmaConta.getMessage().contains("já está na sua carteira"));

		// Sandbox do Asaas: o mesmo cartão devolve o mesmo token em outra conta. Isso não pode impedir a outra conta.
		Long outraConta = novoUsuario(true);
		servico.adicionar(outraConta, visa(), false, "200.10.10.10");
		assertEquals(1, servico.listar(usuarioId).size());
		assertEquals(1, servico.listar(outraConta).size());
	}

	@Test
	void cartaoDiferenteComTokenRepetidoPeloAsaasESalvo() {
		CartaoSalvo primeiro = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		// Sandbox do Asaas: cartões diferentes do mesmo cliente voltam com o mesmo token
		gateway.tokenFixo = primeiro.getAsaasToken();

		CartaoSalvo segundo = servico.adicionar(usuarioId, master(), false, "200.10.10.10");

		assertEquals("4444", segundo.getFinalCartao());
		assertEquals(2, servico.listar(usuarioId).size());
	}

	@Test
	void dadosDoCheckoutCompletamOPerfilParaSalvarOCartao() {
		Long semPerfil = novoUsuario(false);
		com.example.nazomocambique.model.DadosEntrega d = new com.example.nazomocambique.model.DadosEntrega();
		d.setCpf("529.982.247-25"); d.setTelefone("(51) 99999-9999"); d.setCep("90010-000"); d.setEndereco("Rua dos Andradas");
		d.setNumero("100"); d.setBairro("Centro"); d.setCidade("Porto Alegre"); d.setUf("RS");

		assertThrows(CartaoSalvoException.class, () -> servico.adicionar(semPerfil, visa(), false, "200.10.10.10"));
		CartaoSalvo c = servico.adicionar(semPerfil, visa(), false, "200.10.10.10", d);
		assertTrue(c.isPadrao());
	}

	@Test
	void segundoCartaoNaoViraPadraoAMenosQueSejaPedido() {
		servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		CartaoSalvo segundo = servico.adicionar(usuarioId, master(), false, "200.10.10.10");

		assertFalse(segundo.isPadrao());
		List<CartaoSalvo> lista = servico.listar(usuarioId);
		assertEquals(2, lista.size());
		assertTrue(lista.get(0).isPadrao()); // padrão sempre primeiro
		assertEquals(1, lista.stream().filter(CartaoSalvo::isPadrao).count());
	}

	@Test
	void definirComoPadraoNaInclusaoTrocaOPadraoAnterior() {
		servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		CartaoSalvo segundo = servico.adicionar(usuarioId, master(), true, "200.10.10.10");

		assertTrue(segundo.isPadrao());
		List<CartaoSalvo> lista = servico.listar(usuarioId);
		assertEquals(1, lista.stream().filter(CartaoSalvo::isPadrao).count());
		assertEquals(segundo.getId(), lista.get(0).getId());
	}

	@Test
	void trocarOPadraoDeixaApenasUmMarcado() {
		CartaoSalvo primeiro = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		CartaoSalvo segundo = servico.adicionar(usuarioId, master(), false, "200.10.10.10");

		servico.definirPadrao(usuarioId, segundo.getId());

		assertFalse(servico.buscar(usuarioId, primeiro.getId()).orElseThrow().isPadrao());
		assertTrue(servico.buscar(usuarioId, segundo.getId()).orElseThrow().isPadrao());
	}

	@Test
	void removerOPadraoPassaOPadraoParaOCartaoQueSobrou() {
		CartaoSalvo primeiro = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		CartaoSalvo segundo = servico.adicionar(usuarioId, master(), false, "200.10.10.10");

		servico.remover(usuarioId, primeiro.getId());

		List<CartaoSalvo> lista = servico.listar(usuarioId);
		assertEquals(1, lista.size());
		assertEquals(segundo.getId(), lista.get(0).getId());
		assertTrue(lista.get(0).isPadrao());
	}

	@Test
	void cartoesDiferentesComMesmoFinalEBandeiraSaoAceitos() {
		servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		DadosCartao outroVisaMesmoFinal = DadosCartao.deFormulario("Cliente Cartao", "4000 0000 0006 1111", "12/99", "123");

		CartaoSalvo segundo = servico.adicionar(usuarioId, outroVisaMesmoFinal, false, "200.10.10.10");

		assertEquals("1111", segundo.getFinalCartao());
		assertEquals(2, servico.listar(usuarioId).size());
	}

	@Test
	void cartaoRepetidoNaMesmaContaEhBarrado() {
		servico.adicionar(usuarioId, visa(), false, "200.10.10.10");

		assertThrows(CartaoSalvoException.class, () -> servico.adicionar(usuarioId, visa(), false, "200.10.10.10"));
		assertEquals(1, servico.listar(usuarioId).size());
	}

	@Test
	void limiteDeCartoesPorContaEhRespeitadoSemChamarOGateway() {
		String[] numeros = { "4111 1111 1111 1111", "5555 5555 5555 4444", "3782 822463 10005", "4012 8888 8888 1881", "6011 1111 1111 1117" };
		for (String n : java.util.Arrays.copyOf(numeros, CartaoSalvoService.LIMITE)) {
			servico.adicionar(usuarioId, DadosCartao.deFormulario("Cliente Cartao", n, "12/99", "123"), false, "200.10.10.10");
		}
		int chamadas = gateway.tokenizacoes;

		assertThrows(CartaoSalvoException.class, () -> servico.adicionar(usuarioId,
				DadosCartao.deFormulario("Cliente Cartao", "3530 1113 3330 0000", "12/99", "123"), false, "200.10.10.10"));
		assertEquals(chamadas, gateway.tokenizacoes);
	}

	@Test
	void perfilIncompletoNaoChegaAoGateway() {
		Long semPerfil = novoUsuario(false);

		assertThrows(CartaoSalvoException.class, () -> servico.adicionar(semPerfil, visa(), false, "200.10.10.10"));
		assertEquals(0, gateway.tokenizacoes);
	}

	@Test
	void cartaoComDadosInvalidosNaoChegaAoGateway() {
		DadosCartao invalido = DadosCartao.deFormulario("Cliente Cartao", "4111 1111 1111 1112", "12/99", "123");

		assertThrows(CartaoSalvoException.class, () -> servico.adicionar(usuarioId, invalido, false, "200.10.10.10"));
		assertEquals(0, gateway.tokenizacoes);
	}

	@Test
	void cartaoRecusadoPeloGatewayNaoEhGuardado() {
		gateway.recusar = true;

		assertThrows(CartaoRecusadoException.class, () -> servico.adicionar(usuarioId, visa(), false, "200.10.10.10"));
		assertTrue(servico.listar(usuarioId).isEmpty());
	}

	@Test
	void semAsaasConfiguradoNaoGuardaCartao() {
		CartaoSalvoService desligado = servicoCom(false);

		assertFalse(desligado.disponivel());
		assertThrows(PagamentoIndisponivelException.class, () -> desligado.adicionar(usuarioId, visa(), false, "200.10.10.10"));
		assertEquals(0, gateway.tokenizacoes);
	}

	@Test
	void ninguemVeNemMexeNoCartaoDeOutraConta() {
		CartaoSalvo meu = servico.adicionar(usuarioId, visa(), false, "200.10.10.10");
		Long outro = novoUsuario(true);

		assertTrue(servico.buscar(outro, meu.getId()).isEmpty());
		assertTrue(servico.listar(outro).isEmpty());
		assertThrows(CartaoSalvoException.class, () -> servico.remover(outro, meu.getId()));
		assertThrows(CartaoSalvoException.class, () -> servico.definirPadrao(outro, meu.getId()));
		assertEquals(1, servico.listar(usuarioId).size());
	}
}
