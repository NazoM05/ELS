package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.example.nazomocambique.config.AsaasProperties;
import com.example.nazomocambique.model.CartaoSalvo;
import com.example.nazomocambique.model.Categoria;
import com.example.nazomocambique.model.ConfiguracaoCashback;
import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.Genero;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.ConfiguracaoCashbackRepository;
import com.example.nazomocambique.repository.MovimentoCarteiraRepository;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/** Pix do Asaas: gerar a cobrança e confirmar o pedido pelo aviso do webhook (com um gateway falso, sem internet). */
@SpringBootTest
class PagamentoAsaasServiceTests {

	private static final String ID_ASAAS = "pay_555";

	@Autowired
	private PedidoService pedidoService;
	@Autowired
	private GestaoPedidoService gestao;
	@Autowired
	private PedidoRepository pedidoRepository;
	@Autowired
	private ProdutoRepository produtoRepository;
	@Autowired
	private UsuarioRepository usuarioRepository;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private ConfiguracaoCashbackRepository cashbackConfig;
	@Autowired
	private MovimentoCarteiraRepository movimentos;
	@Autowired
	private CartaoSalvoRepository cartaoSalvoRepository;

	private GatewayFalso gateway;
	@Autowired
	private CarteiraService carteiraService;

	private PagamentoAsaasService servico;
	private Long produtoId;
	private Long usuarioId;

	/** Gateway sem internet: conta quantos Pix foram criados e devolve o pagamento que o teste mandar. */
	private static class GatewayFalso implements GatewayPagamento {
		int pixCriados;
		int cobrancasCriadas;
		int consultas;
		int cartoesCobrados;
		int cartoesSalvosCobrados;
		String ultimoToken;
		Long ultimoUsuarioDoToken;
		boolean recusarCartao;
		Parcelamento ultimoParcelamento;
		boolean falhar;
		Pagamento pagamento;
		/** Por padrão o falso não estorna (como antes); os testes de estorno ligam. */
		boolean estornoOk;
		int estornos;
		int estornosBoleto;

		@Override
		public String estornarBoleto(String paymentId) {
			if (!estornoOk) {
				throw new PagamentoIndisponivelException("Estorno indisponível (teste).");
			}
			estornosBoleto++;
			return "https://sandbox.asaas.com/solicitar-estorno/teste-" + paymentId;
		}

		@Override
		public void estornar(String paymentId) {
			if (!estornoOk) {
				throw new PagamentoIndisponivelException("Estorno indisponível (teste).");
			}
			estornos++;
		}

		@Override
		public Pix criarPix(SolicitacaoPix s) {
			pixCriados++;
			return new Pix(ID_ASAAS, "PENDING", "00020126COPIAECOLA", "iVBORw0KGgo=", OffsetDateTime.now().plusMinutes(60));
		}

		@Override
		public Cobranca criarCobrancaHospedada(SolicitacaoCobranca s) {
			cobrancasCriadas++;
			return new Cobranca("pay_hosted_" + cobrancasCriadas, "PENDING",
				s.billingType().equals("CREDIT_CARD") ? "https://sandbox.asaas.com/i/teste" : null,
				s.billingType().equals("BOLETO") ? "https://sandbox.asaas.com/b/pdf/teste" : null);
		}

		/** Cartão direto na API: aprova (CONFIRMED, valor do pedido) ou recusa conforme o teste mandar. */
		@Override
		public Pagamento pagarComCartao(SolicitacaoCartao s) {
			cartoesCobrados++;
			if (recusarCartao) {
				throw new CartaoRecusadoException("Transação não autorizada (teste).");
			}
			ultimoParcelamento = s.parcelamento();
			if (s.parcelamento() != null) {
				// Parcelado: o Asaas devolve a 1ª parcela, ligada ao parcelamento
				java.math.BigDecimal parcela = s.parcelamento().total().divide(java.math.BigDecimal.valueOf(s.parcelamento().vezes()), 2, java.math.RoundingMode.HALF_UP);
				pagamento = new Pagamento("pay_parc_1", "CONFIRMED", s.cobranca().referencia(), parcela, "ins_1");
				return pagamento;
			}
			pagamento = new Pagamento("pay_card_1", "CONFIRMED", s.cobranca().referencia(), s.cobranca().valor());
			return pagamento;
		}

		/** Cartão salvo: só o token chega ao gateway. Aprova ou recusa conforme o teste mandar. */
		@Override
		public Pagamento pagarComCartaoSalvo(SolicitacaoCartaoSalvo s) {
			cartoesSalvosCobrados++;
			ultimoToken = s.token();
			ultimoUsuarioDoToken = s.usuarioId();
			if (recusarCartao) {
				throw new CartaoRecusadoException("Transação não autorizada (teste).");
			}
			pagamento = new Pagamento("pay_card_salvo_1", "CONFIRMED", s.cobranca().referencia(), s.cobranca().valor());
			return pagamento;
		}

		@Override
		public Optional<Pagamento> consultar(String paymentId) {
			consultas++;
			if (falhar) {
				throw new PagamentoIndisponivelException("Asaas fora do ar (teste).");
			}
			return Optional.ofNullable(pagamento);
		}
	}

	@BeforeEach
	void preparar() {
		gateway = new GatewayFalso();
		AsaasProperties props = new AsaasProperties(true, null, "TOKEN", "01234567890123456789012345678901", 60, null);
		servico = new PagamentoAsaasService(props, gateway, pedidoRepository, transactionManager,
				new MockEnvironment());
		// O serviço é montado à mão neste teste: injeta o repositório de cartões salvos (no Spring ele vem por @Autowired)
		ReflectionTestUtils.setField(servico, "cartaoSalvoRepository", cartaoSalvoRepository);
		// Idem para a carteira: sem ela o cashback nunca era creditado e o teste de cashback falhava
		ReflectionTestUtils.setField(servico, "carteiraService", carteiraService);

		Produto p = new Produto();
		p.setNome("Produto pix " + System.nanoTime());
		p.setPreco(50.0f);
		p.setTamanho("P,M");
		p.setCategoria(Categoria.CAMISETA);
		p.setGenero(Genero.UNISSEX);
		Map<String, Integer> estoque = new LinkedHashMap<>();
		estoque.put("P", 5);
		estoque.put("M", 5);
		p.setEstoque(estoque);
		produtoId = produtoRepository.save(p).getId();

		usuarioId = novoUsuario();
	}

	private Long novoUsuario() {
		Usuario u = new Usuario();
		u.setUsername("pix" + System.nanoTime() + "@teste.com");
		u.setNome("Comprador Pix");
		u.setRole("ROLE_USUARIO");
		return usuarioRepository.save(u).getId();
	}

	private Pedido vender() { return vender("PIX"); }

	private Pedido vender(String formaPagamento) {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Comprador Pix");
		d.setCpf("529.982.247-25"); // CPF fictício válido: o checkout exige CPF para a cobrança
		d.setTelefone("(51) 99999-9999");
		d.setCep("90000-000");
		d.setEndereco("Rua A");
		d.setNumero("1");
		d.setBairro("Centro");
		d.setCidade("Porto Alegre");
		d.setUf("RS");
		d.setFormaPagamento(formaPagamento);
		return pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));
	}

	private Pedido ler(Pedido p) {
		return gestao.buscarPorCodigo(p.getCodigo()).orElseThrow();
	}

	@Test
	void pixGeradoFicaGravadoNoPedidoSemMudarAEtapa() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);

		Pedido lido = ler(p);
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, lido.getStatus());
		assertEquals(ID_ASAAS, lido.getAsaasPaymentId());
		assertEquals("00020126COPIAECOLA", lido.getPixCopiaECola());
		assertTrue(lido.isPixAtivo());
	}

	@Test
	void cartaoGeraFaturaHospedadaSemArmazenarDadosDoCartao() {
		Pedido p = vender("CARTAO");
		servico.gerarCobrancaHospedada(p.getId(), usuarioId);

		Pedido lido = ler(p);
		assertEquals("pay_hosted_1", lido.getAsaasPaymentId());
		assertEquals("https://sandbox.asaas.com/i/teste", lido.getAsaasInvoiceUrl());
		assertEquals(1, gateway.cobrancasCriadas);
	}

	// ---------------------------------------------------------------- cartão direto na API

	private static final DadosCartao CARTAO_OK = DadosCartao.deFormulario("Comprador Cartao", "4111 1111 1111 1111", "12/99", "123");

	/** CPF válido e único por chamada (o CPF é único por conta e o pedido exige um CPF válido). */
	private static String cpfValidoNovo() {
		long semente = System.nanoTime();
		int[] d = new int[11];
		for (int i = 0; i < 9; i++) {
			d[i] = (int) (semente % 10);
			semente /= 10;
		}
		d[0] = (d[0] + 1) % 10; // evita sequência de dígitos iguais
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

	private Pedido venderComCartao() {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Comprador Cartao");
		d.setCpf(cpfValidoNovo());
		d.setTelefone("(51) 99999-9999");
		d.setCep("90000-000");
		d.setEndereco("Rua A");
		d.setNumero("1");
		d.setBairro("Centro");
		d.setCidade("Porto Alegre");
		d.setUf("RS");
		d.setFormaPagamento("CARTAO");
		return pedidoService.finalizar(usuarioId, d, List.of(new ItemCarrinho(produtoId, "M", 1)));
	}

	@Test
	void cartaoAprovadoConfirmaOPedidoNaHora() {
		Pedido p = venderComCartao();

		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));

		Pedido lido = ler(p);
		assertEquals(StatusPedido.PAGO, lido.getStatus());
		assertEquals("pay_card_1", lido.getAsaasPaymentId());
		assertEquals(1, gateway.cartoesCobrados);
	}

	@Test
	void cartaoParceladoSemJurosConfirmaEAsOutrasParcelasNaoViramDuplicidade() {
		Pedido p = venderComCartao();

		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10", 2));

		assertEquals(2, gateway.ultimoParcelamento.vezes());
		assertEquals(0, p.getTotal().compareTo(gateway.ultimoParcelamento.total())); // 2x é sem juros
		Pedido lido = ler(p);
		assertEquals(StatusPedido.PAGO, lido.getStatus());
		assertEquals(2, lido.getParcelasCartao());
		assertEquals("ins_1", lido.getAsaasParcelamentoId());
		int linhas = lido.getHistorico().size();

		// O Asaas avisa a 2ª parcela da mesma compra: não é pagamento em duplicidade
		gateway.pagamento = new GatewayPagamento.Pagamento("pay_parc_2", "CONFIRMED", p.getCodigo(), gateway.pagamento.valor(), "ins_1");
		servico.processarNotificacao("pay_parc_2");
		Pedido depois = ler(p);
		assertEquals(StatusPedido.PAGO, depois.getStatus());
		assertEquals("pay_parc_1", depois.getAsaasPaymentId());
		assertEquals(linhas, depois.getHistorico().size());
	}

	@Test
	void cartaoParceladoComJurosCobraOTotalComJuros() {
		Pedido p = venderComCartao();
		var opcoes = com.example.nazomocambique.model.Recursos.padrao().opcoesParcelamento(p.getTotal());
		var ultima = opcoes.get(opcoes.size() - 1);
		org.junit.jupiter.api.Assumptions.assumeTrue(ultima.comJuros(), "pedido pequeno demais para parcelar com juros");

		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10", ultima.vezes()));

		assertEquals(0, ultima.total().compareTo(gateway.ultimoParcelamento.total()));
		assertTrue(ultima.total().compareTo(p.getTotal()) > 0);
		Pedido lido = ler(p);
		assertEquals(StatusPedido.PAGO, lido.getStatus());
		assertEquals(0, ultima.total().compareTo(lido.getTotalCartao()));
	}

	@Test
	void parcelasForaDasOpcoesNaoChegamAoGateway() {
		Pedido p = venderComCartao();
		assertThrows(PagamentoIndisponivelException.class,
				() -> servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10", 13));
		assertEquals(0, gateway.cartoesCobrados);
	}

	@Test
	void parcelaComValorErradoNaoConfirmaOPedido() {
		Pedido p = venderComCartao();
		Pedido lido = ler(p);
		lido.setParcelasCartao(3);
		lido.setTotalCartao(lido.getTotal());
		assertFalse(PagamentoAsaasService.valorConfere(
				new GatewayPagamento.Pagamento("x", "CONFIRMED", p.getCodigo(), new java.math.BigDecimal("1.00"), "ins_9"), lido));
		assertTrue(PagamentoAsaasService.valorConfere(
				new GatewayPagamento.Pagamento("x", "CONFIRMED", p.getCodigo(),
						lido.getTotal().divide(java.math.BigDecimal.valueOf(3), 2, java.math.RoundingMode.HALF_UP), "ins_9"), lido));
	}

	@Test
	void cartaoRecusadoMantemOPedidoAguardandoEPermiteNovaTentativa() {
		Pedido p = venderComCartao();
		gateway.recusarCartao = true;

		assertThrows(CartaoRecusadoException.class, () -> servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());

		gateway.recusarCartao = false;
		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));
		assertEquals(StatusPedido.PAGO, ler(p).getStatus());
	}

	@Test
	void cartaoComDadosInvalidosNaoChegaAoGateway() {
		Pedido p = venderComCartao();
		DadosCartao invalido = DadosCartao.deFormulario("Comprador", "4111 1111 1111 1112", "12/99", "123");

		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartao(p.getId(), usuarioId, invalido, "200.10.10.10"));
		assertEquals(0, gateway.cartoesCobrados);
	}

	@Test
	void cartaoNaoPagaPedidoDeOutroClienteNemPedidoPix() {
		Pedido cartao = venderComCartao();
		Long outro = novoUsuario();
		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartao(cartao.getId(), outro, CARTAO_OK, "200.10.10.10"));

		Pedido pix = vender();
		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartao(pix.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));
		assertEquals(0, gateway.cartoesCobrados);
	}

	@Test
	void pedidoJaPagoNaoEhCobradoDeNovoNoCartao() {
		Pedido p = venderComCartao();
		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));
		assertTrue(servico.pagarComCartao(p.getId(), usuarioId, CARTAO_OK, "200.10.10.10"));

		assertEquals(1, gateway.cartoesCobrados);
	}

	// ---------------------------------------------------------------- cartão salvo na carteira

	private Long salvarCartao(Long donoId, String token, String anoValidade) {
		Usuario dono = usuarioRepository.findById(donoId).orElseThrow();
		return cartaoSalvoRepository.save(new CartaoSalvo(dono, token, "Visa", "1111", "Comprador Cartao", "12", anoValidade, true)).getId();
	}

	@Test
	void cartaoSalvoPagaSoComOTokenEConfirmaOPedido() {
		Pedido p = venderComCartao();
		Long cartaoId = salvarCartao(usuarioId, "tok_abc", "2099");

		assertTrue(servico.pagarComCartaoSalvo(p.getId(), usuarioId, cartaoId, "200.10.10.10"));

		Pedido lido = ler(p);
		assertEquals(StatusPedido.PAGO, lido.getStatus());
		assertEquals("pay_card_salvo_1", lido.getAsaasPaymentId());
		assertEquals("tok_abc", gateway.ultimoToken);
		assertEquals(usuarioId, gateway.ultimoUsuarioDoToken);
		assertEquals(1, gateway.cartoesSalvosCobrados);
		assertEquals(0, gateway.cartoesCobrados); // o caminho do cartão digitado não foi usado
	}

	@Test
	void cartaoSalvoRecusadoMantemOPedidoAguardando() {
		Pedido p = venderComCartao();
		Long cartaoId = salvarCartao(usuarioId, "tok_recusa", "2099");
		gateway.recusarCartao = true;

		assertThrows(CartaoRecusadoException.class, () -> servico.pagarComCartaoSalvo(p.getId(), usuarioId, cartaoId, "200.10.10.10"));
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());
	}

	@Test
	void cartaoSalvoVencidoNaoChegaAoGateway() {
		Pedido p = venderComCartao();
		Long cartaoId = salvarCartao(usuarioId, "tok_vencido", "2020");

		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartaoSalvo(p.getId(), usuarioId, cartaoId, "200.10.10.10"));
		assertEquals(0, gateway.cartoesSalvosCobrados);
	}

	@Test
	void cartaoSalvoDeOutraContaNaoPodeSerUsado() {
		Pedido p = venderComCartao();
		Long outro = novoUsuario();
		Long cartaoDoOutro = salvarCartao(outro, "tok_do_outro", "2099");

		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartaoSalvo(p.getId(), usuarioId, cartaoDoOutro, "200.10.10.10"));
		assertEquals(0, gateway.cartoesSalvosCobrados);
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());
	}

	@Test
	void cartaoSalvoNaoPagaPedidoPixNemPedidoDeOutroCliente() {
		Long cartaoId = salvarCartao(usuarioId, "tok_pix", "2099");
		Pedido pix = vender();
		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartaoSalvo(pix.getId(), usuarioId, cartaoId, "200.10.10.10"));

		Pedido cartao = venderComCartao();
		Long outro = novoUsuario();
		Long cartaoOutro = salvarCartao(outro, "tok_outro2", "2099");
		assertThrows(PagamentoIndisponivelException.class, () -> servico.pagarComCartaoSalvo(cartao.getId(), outro, cartaoOutro, "200.10.10.10"));
		assertEquals(0, gateway.cartoesSalvosCobrados);
	}

	@Test
	void boletoGravaLinkDoPdfParaOCliente() {
		Pedido p = vender("BOLETO");
		servico.gerarCobrancaHospedada(p.getId(), usuarioId);

		Pedido lido = ler(p);
		assertEquals("pay_hosted_1", lido.getAsaasPaymentId());
		assertEquals("https://sandbox.asaas.com/b/pdf/teste", lido.getAsaasBankSlipUrl());
		assertEquals(1, gateway.cobrancasCriadas);
	}

	@Test
	void pixAindaValidoNaoEhGeradoDeNovo() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		servico.gerarPix(p.getId(), usuarioId);

		assertEquals(1, gateway.pixCriados);
	}

	@Test
	void pedidoDeOutroClienteNaoGeraPix() {
		Pedido p = vender();
		Long outro = novoUsuario();

		assertThrows(PagamentoIndisponivelException.class, () -> servico.gerarPix(p.getId(), outro));
		assertEquals(0, gateway.pixCriados);
	}

	@Test
	void pagamentoAprovadoConfirmaOPedidoUmaVezSo() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());

		servico.processarNotificacao(ID_ASAAS);
		Pedido pago = ler(p);
		assertEquals(StatusPedido.PAGO, pago.getStatus());
		assertEquals("RECEIVED", pago.getAsaasStatus());
		int linhas = pago.getHistorico().size();

		servico.processarNotificacao(ID_ASAAS); // aviso repetido
		assertEquals(linhas, ler(p).getHistorico().size());
		assertEquals("Asaas", ler(p).getHistoricoRecente().get(0).getResponsavel());
	}

	/** Liga o cashback só durante o teste e devolve a configuração como estava (o banco é compartilhado). */
	private void comCashbackAtivo(Runnable teste) {
		ConfiguracaoCashback c = cashbackConfig.findById(1L).orElseGet(ConfiguracaoCashback::new);
		boolean estava = c.isAtivo();
		java.math.BigDecimal percentual = c.getPercentual(), minimo = c.getMinimoCompra(), limite = c.getLimitePorCompra();
		// Regra conhecida, independente do que outro teste deixou gravado no banco compartilhado
		c.setAtivo(true);
		c.setPercentual(new java.math.BigDecimal("5"));
		c.setMinimoCompra(java.math.BigDecimal.ZERO);
		c.setLimitePorCompra(new java.math.BigDecimal("500.00"));
		cashbackConfig.save(c);
		try {
			teste.run();
		} finally {
			c.setAtivo(estava);
			c.setPercentual(percentual);
			c.setMinimoCompra(minimo);
			c.setLimitePorCompra(limite);
			cashbackConfig.save(c);
		}
	}

	@Test
	void pagamentoComValorDiferenteNaoGeraCashback() {
		comCashbackAtivo(() -> {
			Pedido p = vender();
			servico.gerarPix(p.getId(), usuarioId);

			gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal().subtract(BigDecimal.ONE));
			servico.processarNotificacao(ID_ASAAS);

			assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());
			assertTrue(movimentos.findByReferencia("CASHBACK-PEDIDO-" + p.getId()).isEmpty());
		});
	}

	@Test
	void pagamentoComValorMaiorQueOPedidoTambemNaoGeraCashback() {
		comCashbackAtivo(() -> {
			Pedido p = vender();
			servico.gerarPix(p.getId(), usuarioId);

			gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal().add(BigDecimal.TEN));
			servico.processarNotificacao(ID_ASAAS);

			assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());
			assertTrue(movimentos.findByReferencia("CASHBACK-PEDIDO-" + p.getId()).isEmpty());
		});
	}

	@Test
	void pagamentoComValorExatoGeraCashbackUmaVezSo() {
		comCashbackAtivo(() -> {
			Pedido p = vender();
			servico.gerarPix(p.getId(), usuarioId);

			gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());
			servico.processarNotificacao(ID_ASAAS);
			servico.processarNotificacao(ID_ASAAS); // aviso repetido

			assertEquals(StatusPedido.PAGO, ler(p).getStatus());
			assertTrue(movimentos.findByReferencia("CASHBACK-PEDIDO-" + p.getId()).isPresent());
		});
	}

	@Test
	void pagamentoPendenteOuComValorDiferenteNaoConfirma() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);

		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "PENDING", p.getCodigo(), p.getTotal());
		servico.processarNotificacao(ID_ASAAS);
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());

		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal().subtract(BigDecimal.ONE));
		servico.processarNotificacao(ID_ASAAS);
		Pedido lido = ler(p);
		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, lido.getStatus());
		assertTrue(lido.getHistoricoRecente().get(0).getObservacao().contains("valor diferente"));
	}

	@Test
	void pagamentoAprovadoDepoisDoCancelamentoNaoReabreOPedido() {
		Pedido p = vender();
		gestao.atualizar(p.getCodigo(), StatusPedido.CANCELADO, "", "Cliente desistiu", "Ana");
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());

		servico.processarNotificacao(ID_ASAAS);

		Pedido lido = ler(p);
		assertEquals(StatusPedido.CANCELADO, lido.getStatus());
		assertNotNull(lido.getHistoricoRecente().get(0).getObservacao());
		// O gateway falso não sabe estornar: o pedido guarda a pendência de estorno para nova tentativa.
		assertTrue(lido.getHistoricoRecente().get(0).getObservacao().contains("estorno automático falhou"));
		assertEquals("approved_refund_pending", lido.getAsaasStatus());
	}

	private void vencerEspera(Pedido p) {
		Pedido lido = ler(p);
		lido.setEstornoProximaEm(java.time.LocalDateTime.now().minusMinutes(1));
		pedidoRepository.save(lido);
	}

	@Test
	void estornoQueFalhaEhReprocessadoEConfirmadoPeloAsaas() {
		Pedido p = vender();
		gestao.atualizar(p.getCodigo(), StatusPedido.CANCELADO, "", "Cliente desistiu", "Ana");
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());
		servico.processarNotificacao(ID_ASAAS);
		assertEquals("SOLICITADO", ler(p).getEstornoStatus());
		assertEquals(1, ler(p).getEstornoTentativas());

		// Ainda não chegou a vez: nada acontece
		gateway.estornoOk = true;
		servico.reprocessarEstornos();
		assertEquals(0, gateway.estornos);

		vencerEspera(p);
		servico.reprocessarEstornos();
		assertEquals(1, gateway.estornos);
		assertEquals("EM_PROCESSAMENTO", ler(p).getEstornoStatus());

		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "REFUNDED", p.getCodigo(), p.getTotal());
		vencerEspera(p);
		servico.reprocessarEstornos();
		assertEquals("CONFIRMADO", ler(p).getEstornoStatus());
		assertTrue(ler(p).getHistoricoRecente().get(0).getObservacao().contains("Estorno confirmado"));
	}

	@Test
	void boletoPagoECanceladoAbreReembolsoNoAsaasEGuardaOLinkParaOCliente() {
		Pedido p = vender("BOLETO");
		gestao.atualizar(p.getCodigo(), StatusPedido.CANCELADO, "", "Cliente desistiu", "Ana");
		gateway.estornoOk = true;
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());
		servico.processarNotificacao(ID_ASAAS);

		Pedido lido = ler(p);
		assertEquals(1, gateway.estornosBoleto);
		assertEquals(0, gateway.estornos); // o /refund de cartão e Pix não serve para boleto
		assertEquals("EM_PROCESSAMENTO", lido.getEstornoStatus());
		assertEquals("https://sandbox.asaas.com/solicitar-estorno/teste-" + ID_ASAAS, lido.getEstornoLinkBoleto());
		assertTrue(lido.getHistoricoRecente().stream().anyMatch(h -> h.getObservacao() != null && h.getObservacao().contains("Reembolso do boleto")));

		// quando o cliente informa a conta e o Asaas devolve, a conferência agendada confirma
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "REFUNDED", p.getCodigo(), p.getTotal());
		vencerEspera(p);
		servico.reprocessarEstornos();
		assertEquals("CONFIRMADO", ler(p).getEstornoStatus());
		assertEquals(1, gateway.estornosBoleto);
	}

	@Test
	void estornoDesisteDepoisDoLimiteEPedeAcaoManual() {
		Pedido p = vender();
		gestao.atualizar(p.getCodigo(), StatusPedido.CANCELADO, "", "Cliente desistiu", "Ana");
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());
		servico.processarNotificacao(ID_ASAAS);
		for (int i = 0; i < PagamentoAsaasService.MAX_TENTATIVAS_ESTORNO; i++) {
			vencerEspera(p);
			servico.reprocessarEstornos();
		}
		Pedido lido = ler(p);
		assertEquals("FALHOU", lido.getEstornoStatus());
		assertTrue(lido.getHistoricoRecente().get(0).getObservacao().contains("manualmente"));
	}

	@Test
	void segundoPagamentoAprovadoNaoTrocaACobrancaDoPedidoPagoEAvisaUmaVezSo() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());
		servico.processarNotificacao(ID_ASAAS);
		assertEquals(StatusPedido.PAGO, ler(p).getStatus());

		// Outra cobrança do mesmo pedido, também paga (duplicidade): o pedido segue com a cobrança original.
		gateway.pagamento = new GatewayPagamento.Pagamento("pay_777", "RECEIVED", p.getCodigo(), p.getTotal());
		servico.processarNotificacao("pay_777");

		Pedido lido = ler(p);
		assertEquals(StatusPedido.PAGO, lido.getStatus());
		assertEquals(ID_ASAAS, lido.getAsaasPaymentId());
		assertTrue(lido.getHistoricoRecente().get(0).getObservacao().contains("Pagamento adicional #pay_777"));
		int linhas = lido.getHistorico().size();

		servico.processarNotificacao("pay_777"); // aviso repetido
		assertEquals(linhas, ler(p).getHistorico().size());
	}

	@Test
	void pagamentoDesconhecidoOuSemPedidoEhIgnorado() {
		gateway.pagamento = null;
		servico.processarNotificacao("pay_999");

		gateway.pagamento = new GatewayPagamento.Pagamento("pay_999", "RECEIVED", "EL-000000-ZZZZ", new BigDecimal("10.00"));
		servico.processarNotificacao("pay_999");
	}

	@Test
	void sincronizarPedidoConfirmaPagamentoQueOWebhookNaoAvisou() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());

		assertTrue(servico.sincronizarPedido(p.getId(), usuarioId));

		assertEquals(StatusPedido.PAGO, ler(p).getStatus());
	}

	@Test
	void sincronizarPedidoNaoConsultaOAsaasMaisQueUmaVezPorIntervalo() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "PENDING", p.getCodigo(), p.getTotal());

		assertTrue(servico.sincronizarPedido(p.getId(), usuarioId));
		assertTrue(!servico.sincronizarPedido(p.getId(), usuarioId));

		assertEquals(1, gateway.consultas);
	}

	@Test
	void sincronizarPedidoIgnoraPedidoSemCobrancaOuDeOutroCliente() {
		Pedido semPix = vender();
		Pedido comPix = vender();
		servico.gerarPix(comPix.getId(), usuarioId);
		Long outro = novoUsuario();

		assertTrue(!servico.sincronizarPedido(semPix.getId(), usuarioId));
		assertTrue(!servico.sincronizarPedido(comPix.getId(), outro));
		assertEquals(0, gateway.consultas);
	}

	@Test
	void falhaDoAsaasNaSincronizacaoNaoQuebraENaoMudaOPedido() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.falhar = true;

		assertTrue(!servico.sincronizarPedido(p.getId(), usuarioId));

		assertEquals(StatusPedido.AGUARDANDO_PAGAMENTO, ler(p).getStatus());
	}

	@Test
	void sincronizarPendentesConfirmaOsPedidosPagos() {
		Pedido p = vender();
		servico.gerarPix(p.getId(), usuarioId);
		gateway.pagamento = new GatewayPagamento.Pagamento(ID_ASAAS, "RECEIVED", p.getCodigo(), p.getTotal());

		servico.sincronizarPendentes();

		assertEquals(StatusPedido.PAGO, ler(p).getStatus());
	}
}
