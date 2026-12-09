package com.example.nazomocambique.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.nazomocambique.config.AsaasProperties;
import com.example.nazomocambique.model.CartaoSalvo;
import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.GatewayPagamento.CartaoTokenizado;
import com.example.nazomocambique.service.GatewayPagamento.SolicitacaoTokenizacao;

/**
 * Carteira de cartões do cliente: guarda só o token do Asaas (nunca número completo nem CVV). Um ou mais cartões por
 * conta, um deles pode ser o padrão (pré-selecionado no checkout). A chamada ao gateway fica fora de transação.
 */
@Service
public class CartaoSalvoService {

	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CartaoSalvoService.class);

	/** Máximo de cartões por conta (evita uso da tela para testar cartões em massa). */
	public static final int LIMITE = 5;

	private final CartaoSalvoRepository cartoes;
	private final UsuarioRepository usuarios;
	private final GatewayPagamento gateway;
	private final AsaasProperties props;
	private final TransactionTemplate tx;

	public CartaoSalvoService(CartaoSalvoRepository cartoes, UsuarioRepository usuarios,
			@Qualifier("asaasClient") GatewayPagamento gateway, AsaasProperties props,
			PlatformTransactionManager transactionManager) {
		this.cartoes = cartoes;
		this.usuarios = usuarios;
		this.gateway = gateway;
		this.props = props;
		this.tx = new TransactionTemplate(transactionManager);
	}

	/** Sem o Asaas configurado não há como validar o cartão, então a carteira de cartões fica só para consulta. */
	public boolean disponivel() {
		return props.configurado();
	}

	@Transactional(readOnly = true)
	public List<CartaoSalvo> listar(Long usuarioId) {
		return cartoes.findByUsuarioIdOrderByPadraoDescCriadoEmAscIdAsc(usuarioId);
	}

	/** Só o dono enxerga o cartão (id de outra conta devolve vazio). */
	@Transactional(readOnly = true)
	public Optional<CartaoSalvo> buscar(Long usuarioId, Long cartaoId) {
		if (usuarioId == null || cartaoId == null) {
			return Optional.empty();
		}
		return cartoes.findByIdAndUsuarioId(cartaoId, usuarioId);
	}

	/**
	 * Valida o cartão no Asaas e guarda o token. O primeiro cartão da conta vira o padrão automaticamente.
	 *
	 * @throws CartaoSalvoException se os dados estão errados, o limite foi atingido, o cartão já existe ou falta cadastro
	 * @throws CartaoRecusadoException se o Asaas não aceitou o cartão
	 * @throws PagamentoIndisponivelException se o Asaas não respondeu ou não está configurado
	 */
	public CartaoSalvo adicionar(Long usuarioId, DadosCartao cartao, boolean definirPadrao, String ip) {
		return adicionar(usuarioId, cartao, definirPadrao, ip, null);
	}

	/**
	 * Mesmo que {@link #adicionar(Long, DadosCartao, boolean, String)}, completando o titular com os dados digitados no
	 * checkout (CPF, telefone e endereço) quando o perfil ainda não os tem. {@code contato} pode ser null.
	 */
	public CartaoSalvo adicionar(Long usuarioId, DadosCartao cartao, boolean definirPadrao, String ip,
			com.example.nazomocambique.model.DadosEntrega contato) {
		if (!disponivel()) {
			throw new PagamentoIndisponivelException("Salvar cartão não está disponível no momento.");
		}
		if (cartao == null || !cartao.validar().isEmpty()) {
			throw new CartaoSalvoException("Confira os dados do cartão e digite-os novamente.");
		}
		Usuario usuario = usuarios.findById(usuarioId).orElseThrow(() -> new CartaoSalvoException("Conta não encontrada."));
		if (cartoes.countByUsuarioId(usuarioId) >= LIMITE) {
			throw new CartaoSalvoException("Você já tem " + LIMITE + " cartões salvos. Remova um para adicionar outro.");
		}
		String email = usuario.getEmail();
		if (email == null || email.isBlank()) {
			email = usuario.getUsername();
		}
		if (email == null || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) {
			throw new CartaoSalvoException("Cadastre um e-mail válido na sua conta para salvar um cartão.");
		}
		String cpf = primeiro(usuario.getCpf(), contato == null ? null : contato.getCpf()).replaceAll("\\D", "");
		String telefone = primeiro(usuario.getTelefone(), contato == null ? null : contato.getTelefone());
		// Endereço do titular: o do perfil; se o perfil não tem, o digitado no checkout (sempre o conjunto inteiro)
		boolean enderecoDoPerfil = !vazio(usuario.getCep()) && !vazio(usuario.getNumero());
		String cep = enderecoDoPerfil || contato == null ? usuario.getCep() : contato.getCep();
		String endereco = enderecoDoPerfil || contato == null ? usuario.getEndereco() : contato.getEndereco();
		String numeroEnd = enderecoDoPerfil || contato == null ? usuario.getNumero() : contato.getNumero();
		String complemento = enderecoDoPerfil || contato == null ? usuario.getComplemento() : contato.getComplemento();
		String bairro = enderecoDoPerfil || contato == null ? usuario.getBairro() : contato.getBairro();
		if (cpf.length() != 11 && cpf.length() != 14) {
			throw new CartaoSalvoException("Informe um CPF válido no seu perfil para salvar um cartão.");
		}
		if (vazio(cep) || vazio(numeroEnd) || vazio(telefone)) {
			throw new CartaoSalvoException("Complete seu perfil (telefone, CEP e número do endereço) para salvar um cartão.");
		}
		// Cartão repetido é barrado antes de ir ao Asaas (evita gerar token à toa); a gravação confere de novo
		String numero = cartao.numero();
		if (cartoes.existsByUsuarioIdAndBandeiraAndFinalCartaoAndMesValidadeAndAnoValidade(usuarioId, cartao.bandeira(),
				numero.substring(numero.length() - 4), cartao.mesValidade(), cartao.anoValidade())) {
			throw new CartaoSalvoException("Este cartão já está na sua carteira.");
		}
		String nome = vazio(usuario.getNome()) ? cartao.nome() : usuario.getNome();

		CartaoTokenizado tokenizado = gateway.tokenizarCartao(new SolicitacaoTokenizacao(usuarioId, cartao, nome,
				email.trim(), cpf, telefone, cep, endereco, numeroEnd, complemento, bairro,
				ip == null || ip.isBlank() ? "127.0.0.1" : ip));

		// Gravação numa transação própria (a chamada ao Asaas acima ficou fora dela)
		return tx.execute(status -> gravar(usuarioId, usuario, cartao, tokenizado, definirPadrao));
	}

	private CartaoSalvo gravar(Long usuarioId, Usuario usuario, DadosCartao cartao, CartaoTokenizado t, boolean definirPadrao) {
		if (cartoes.existsByUsuarioIdAndBandeiraAndFinalCartaoAndMesValidadeAndAnoValidade(usuarioId, t.bandeira(),
				t.finalCartao(), cartao.mesValidade(), cartao.anoValidade())) {
			throw new CartaoSalvoException("Este cartão já está na sua carteira.");
		}
		// O Asaas devolve o mesmo token quando o mesmo cartão é tokenizado de novo: sem esta conferência o INSERT
		// estourava a restrição única (usuario_id, asaas_token) e a tela mostrava erro 500.
		if (cartoes.existsByUsuarioIdAndAsaasToken(usuarioId, t.token())) {
			throw new CartaoSalvoException("Este cartão já está na sua carteira.");
		}
		boolean primeiro = cartoes.countByUsuarioId(usuarioId) == 0;
		boolean padrao = primeiro || definirPadrao;
		if (padrao) {
			limparPadrao(usuarioId);
		}
		return cartoes.save(new CartaoSalvo(usuario, t.token(), t.bandeira(), t.finalCartao(), cartao.nome(),
				cartao.mesValidade(), cartao.anoValidade(), padrao));
	}

	/** Remove só da loja (o token deixa de ser usado). Se era o padrão, o cartão mais antigo que sobrar assume. */
	@Transactional
	public void remover(Long usuarioId, Long cartaoId) {
		CartaoSalvo cartao = cartoes.findByIdAndUsuarioId(cartaoId, usuarioId)
				.orElseThrow(() -> new CartaoSalvoException("Cartão não encontrado."));
		boolean eraPadrao = cartao.isPadrao();
		cartoes.delete(cartao);
		cartoes.flush();
		if (eraPadrao) {
			cartoes.findByUsuarioIdOrderByPadraoDescCriadoEmAscIdAsc(usuarioId).stream().findFirst().ifPresent(c -> {
				c.setPadrao(true);
				cartoes.save(c);
			});
		}
	}

	@Transactional
	public void definirPadrao(Long usuarioId, Long cartaoId) {
		CartaoSalvo alvo = cartoes.findByIdAndUsuarioId(cartaoId, usuarioId)
				.orElseThrow(() -> new CartaoSalvoException("Cartão não encontrado."));
		limparPadrao(usuarioId);
		alvo.setPadrao(true);
		cartoes.save(alvo);
	}

	private void limparPadrao(Long usuarioId) {
		for (CartaoSalvo c : cartoes.findByUsuarioIdOrderByPadraoDescCriadoEmAscIdAsc(usuarioId)) {
			if (c.isPadrao()) {
				c.setPadrao(false);
				cartoes.save(c);
			}
		}
		cartoes.flush();
	}

	private static boolean vazio(String s) {
		return s == null || s.isBlank();
	}

	private static String primeiro(String a, String b) {
		return a != null && !a.isBlank() ? a : (b == null ? "" : b);
	}
}
