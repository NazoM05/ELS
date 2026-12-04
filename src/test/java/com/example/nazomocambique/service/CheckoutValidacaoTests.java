package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Formulário de entrega do checkout (unitário, sem banco): cada erro que o cliente pode cometer ao preencher volta
 * como mensagem no campo certo, e nada é consultado nem gravado antes de o formulário estar correto.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CheckoutValidacaoTests {

	@Mock
	private ProdutoRepository produtoRepository;
	@Mock
	private PedidoRepository pedidoRepository;
	@Mock
	private UsuarioRepository usuarioRepository;
	@Mock
	private FreteService freteService;

	private PedidoService pedidoService;
	private final List<ItemCarrinho> carrinho = List.of(new ItemCarrinho(1L, "M", 1));

	@BeforeEach
	void preparar() {
		pedidoService = new PedidoService(produtoRepository, pedidoRepository, usuarioRepository, freteService);
	}

	/** Formulário preenchido corretamente, como um cliente faria. */
	static DadosEntrega correto() {
		DadosEntrega d = new DadosEntrega();
		d.setNome("Maria Souza");
		d.setCpf("529.982.247-25");
		d.setTelefone("(51) 99999-1234");
		d.setCep("90010-000");
		d.setEndereco("Rua dos Andradas");
		d.setNumero("100");
		d.setComplemento("Apto 302");
		d.setBairro("Centro");
		d.setCidade("Porto Alegre");
		d.setUf("RS");
		d.setFormaPagamento("PIX");
		return d;
	}

	private CheckoutException erroCom(Consumer<DadosEntrega> errar) {
		DadosEntrega d = correto();
		errar.accept(d);
		CheckoutException e = assertThrows(CheckoutException.class, () -> pedidoService.finalizar(1L, d, carrinho));
		verify(pedidoRepository, never()).save(any());
		return e;
	}

	@Test
	void formularioCorreto_passaDaValidacaoESoEntaoProcuraOCliente() {
		// Sem cliente no banco (mock vazio) o serviço passa da validação e falha só ao buscar o usuário
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> pedidoService.finalizar(1L, correto(), carrinho));
		assertTrue(e.getMessage().contains("Usuário não encontrado"));
	}

	@Test
	void semDadosDeEntrega() {
		CheckoutException e = assertThrows(CheckoutException.class, () -> pedidoService.finalizar(1L, null, carrinho));
		assertTrue(e.getErrosCampos().containsKey("entrega"));
	}

	@Test
	void carrinhoVazioOuNulo() {
		assertTrue(assertThrows(CheckoutException.class, () -> pedidoService.finalizar(1L, correto(), List.of()))
				.getMensagens().contains("Seu carrinho está vazio."));
		assertTrue(assertThrows(CheckoutException.class, () -> pedidoService.finalizar(1L, correto(), null))
				.getMensagens().contains("Seu carrinho está vazio."));
		verifyNoInteractions(usuarioRepository, pedidoRepository);
	}

	@Test
	void nomeDeQuemRecebeCurtoOuLongo() {
		assertTrue(erroCom(d -> d.setNome("A")).getErrosCampos().get("nome").contains("2 a 80"));
		assertTrue(erroCom(d -> d.setNome("   ")).getErrosCampos().containsKey("nome"));
		assertTrue(erroCom(d -> d.setNome("N".repeat(81))).getErrosCampos().containsKey("nome"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "123", "529.982.247-24", "111.111.111-11", "000.000.000-00", "abc.def.ghi-jk" })
	void cpfInvalido(String cpf) {
		assertTrue(erroCom(d -> d.setCpf(cpf)).getErrosCampos().get("cpf").contains("CPF válido"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "52998224725", "529.982.247-25", " 529 982 247 25 " })
	void cpfValidoComOuSemMascara(String cpf) {
		DadosEntrega d = correto();
		d.setCpf(cpf);
		assertThrows(IllegalArgumentException.class, () -> pedidoService.finalizar(1L, d, carrinho),
				"passou da validação e só parou ao buscar o cliente");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "99999-1234", "(51) 9999-123", "(51) 99999-12345" })
	void telefoneSemDddOuComDigitosErrados(String telefone) {
		assertTrue(erroCom(d -> d.setTelefone(telefone)).getErrosCampos().get("telefone").contains("DDD"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "9001-000", "900100001", "abcde-fgh" })
	void cepComQuantidadeErradaDeDigitos(String cep) {
		assertEquals("O CEP deve ter 8 números.", erroCom(d -> d.setCep(cep)).getErrosCampos().get("cep"));
	}

	@Test
	void ruaNumeroBairroECidadeEmBranco() {
		CheckoutException e = erroCom(d -> {
			d.setEndereco(" ");
			d.setNumero("");
			d.setBairro(null);
			d.setCidade("");
		});
		assertTrue(e.getErrosCampos().keySet().containsAll(List.of("endereco", "numero", "bairro", "cidade")),
				e.getErrosCampos()::toString);
	}

	@Test
	void complementoLongoDemais() {
		assertTrue(erroCom(d -> d.setComplemento("C".repeat(61))).getErrosCampos().containsKey("complemento"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "XX", "Rio Grande do Sul", "R" })
	void estadoInvalido(String uf) {
		assertEquals("Escolha o estado.", erroCom(d -> d.setUf(uf)).getErrosCampos().get("uf"));
	}

	@Test
	void ufEmMinusculasEAceita() {
		DadosEntrega d = correto();
		d.setUf("rs");
		assertThrows(IllegalArgumentException.class, () -> pedidoService.finalizar(1L, d, carrinho));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "DINHEIRO", "fiado" })
	void formaDePagamentoInexistente(String forma) {
		assertTrue(erroCom(d -> d.setFormaPagamento(forma)).getErrosCampos().containsKey("formaPagamento"));
	}

	@Test
	void formaDePagamentoEmMinusculasEAceita() {
		DadosEntrega d = correto();
		d.setFormaPagamento(" boleto ");
		assertThrows(IllegalArgumentException.class, () -> pedidoService.finalizar(1L, d, carrinho));
	}

	@Test
	void variosErrosVoltamTodosDeUmaVez() {
		CheckoutException e = erroCom(d -> {
			d.setNome("");
			d.setCpf("1");
			d.setCep("1");
			d.setUf("");
		});
		assertTrue(e.getErrosCampos().size() >= 4, e.getErrosCampos()::toString);
		assertFalse(e.getMessage().isBlank());
	}

	@Test
	void itemNuloNoCarrinho() {
		java.util.ArrayList<ItemCarrinho> comNulo = new java.util.ArrayList<>(carrinho);
		comNulo.add(null);
		CheckoutException e = assertThrows(CheckoutException.class, () -> pedidoService.finalizar(1L, correto(), comNulo));
		assertTrue(e.getMensagens().get(0).contains("item inválido"));
	}
}
