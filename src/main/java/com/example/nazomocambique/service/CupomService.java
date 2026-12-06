package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Cupom;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.CupomRepository;
import com.example.nazomocambique.repository.PedidoRepository;

/**
 * Cupons de desconto e o relatório de uso por parceiro. Um uso é um pedido NÃO cancelado com o código; o pedido
 * cancelado devolve o uso. Vendas "pagas" são pedidos que passaram do pagamento (pago, em separação, ... entregue).
 */
@Service
public class CupomService {

	public static final Pattern CODIGO = Pattern.compile("^[A-Z0-9_-]{3,30}$");

	public static class CupomException extends RuntimeException {
		public CupomException(String mensagem) {
			super(mensagem);
		}
	}

	/** Cupom aceito para uma compra e o desconto calculado sobre o subtotal dos produtos. */
	public record Aplicacao(String codigo, BigDecimal desconto, String descricao) {
	}

	/** Linha do relatório de parcerias. */
	public record Resumo(Cupom cupom, long usos, long pagos, long cancelados, long clientes, BigDecimal vendas,
			BigDecimal descontoConcedido, BigDecimal comissao, LocalDateTime ultimoUso) {
		public BigDecimal getTicketMedio() {
			return pagos == 0 ? BigDecimal.ZERO : vendas.divide(BigDecimal.valueOf(pagos), 2, RoundingMode.HALF_UP);
		}

		public String getUsosTexto() {
			Integer lim = cupom.getLimiteUsos();
			return lim == null ? String.valueOf(usos) : usos + " de " + lim;
		}
	}

	private final CupomRepository cupons;
	private final PedidoRepository pedidos;
	private final CupomConfigService config;

	public CupomService(CupomRepository cupons, PedidoRepository pedidos, CupomConfigService config) {
		this.cupons = cupons;
		this.pedidos = pedidos;
		this.config = config;
	}

	/** Chave geral ligada em Configurações > Cupons e parcerias. */
	public boolean ligado() {
		return config != null && config.ligado();
	}

	public static String normalizar(String codigo) {
		return codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT);
	}

	static boolean pago(StatusPedido s) {
		return s != null && s != StatusPedido.AGUARDANDO_PAGAMENTO && s != StatusPedido.CANCELADO;
	}

	// ---------------------------------------------------------------- uso no checkout

	/**
	 * Confere o cupom sem travar (prévia na tela do checkout). "subtotal" = todos os produtos (vale para o mínimo);
	 * "elegivel" = só os produtos sem desconto (Outlet/promoção), sobre os quais o cupom calcula o desconto.
	 */
	@Transactional(readOnly = true)
	public Aplicacao conferir(String codigo, Long usuarioId, BigDecimal subtotal, BigDecimal elegivel) {
		if (!ligado()) throw new CupomException("Cupons não estão disponíveis no momento.");
		Cupom c = cupons.findByCodigo(normalizar(codigo))
				.orElseThrow(() -> new CupomException("Cupom não encontrado. Confira o código."));
		return validar(c, usuarioId, subtotal, elegivel);
	}

	/** Confere e trava o cupom; chamar dentro da transação que grava o pedido. */
	@Transactional
	public Aplicacao usar(String codigo, Long usuarioId, BigDecimal subtotal, BigDecimal elegivel) {
		if (!ligado()) throw new CupomException("Cupons não estão disponíveis no momento.");
		Cupom c = cupons.buscarParaUsar(normalizar(codigo))
				.orElseThrow(() -> new CupomException("Cupom não encontrado. Confira o código."));
		return validar(c, usuarioId, subtotal, elegivel);
	}

	private Aplicacao validar(Cupom c, Long usuarioId, BigDecimal subtotal, BigDecimal elegivel) {
		if (!ligado()) throw new CupomException("Cupons não estão disponíveis no momento.");
		LocalDate hoje = LocalDate.now();
		if (!c.isAtivo()) throw new CupomException("Este cupom não está mais ativo.");
		if (c.getValidoDe() != null && hoje.isBefore(c.getValidoDe())) {
			throw new CupomException("Este cupom ainda não começou a valer.");
		}
		if (c.getValidoAte() != null && hoje.isAfter(c.getValidoAte())) throw new CupomException("Este cupom já venceu.");
		if (c.getMinimoPedido() != null && (subtotal == null || subtotal.compareTo(c.getMinimoPedido()) < 0)) {
			throw new CupomException("Este cupom vale para compras a partir de R$ "
					+ String.format(Locale.forLanguageTag("pt-BR"), "%,.2f", c.getMinimoPedido()) + " em produtos.");
		}
		if (c.getLimiteUsos() != null
				&& pedidos.countByCupomCodigoAndStatusNot(c.getCodigo(), StatusPedido.CANCELADO) >= c.getLimiteUsos()) {
			throw new CupomException("Este cupom já atingiu o limite de usos.");
		}
		if (c.getLimitePorCliente() != null && usuarioId != null && pedidos.countByCupomCodigoAndUsuarioIdAndStatusNot(
				c.getCodigo(), usuarioId, StatusPedido.CANCELADO) >= c.getLimitePorCliente()) {
			throw new CupomException("Você já usou este cupom o máximo de vezes permitido.");
		}
		if (elegivel == null || elegivel.signum() <= 0) {
			throw new CupomException("Os produtos do carrinho já estão com desconto (Outlet ou promoção) e não somam com cupom.");
		}
		BigDecimal desconto = c.descontoPara(elegivel);
		if (desconto.signum() <= 0) throw new CupomException("Este cupom não dá desconto nesta compra.");
		boolean parcial = subtotal != null && elegivel.compareTo(subtotal) < 0;
		String texto = c.getValorFormatado() + " de desconto " + (parcial ? "nos produtos sem promoção" : "nos produtos")
				+ (c.getParceiro() == null || c.getParceiro().isBlank() ? "" : " · parceria " + c.getParceiro());
		return new Aplicacao(c.getCodigo(), desconto, texto);
	}

	// ---------------------------------------------------------------- cadastro (painel)

	@Transactional(readOnly = true)
	public List<Cupom> listar() {
		return cupons.findAllByOrderByCriadoEmDesc();
	}

	@Transactional(readOnly = true)
	public Optional<Cupom> porId(Long id) {
		return cupons.findById(id);
	}

	/** Cria (id null) ou altera um cupom. O código não muda depois de criado (os pedidos guardam o código). */
	@Transactional
	public Cupom salvar(Long id, String codigo, String parceiro, String descricao, String tipo, BigDecimal valor,
			BigDecimal minimoPedido, LocalDate validoDe, LocalDate validoAte, Integer limiteUsos, Integer limitePorCliente,
			BigDecimal comissaoPercentual, boolean ativo) {
		Cupom c = id == null ? new Cupom() : cupons.findById(id).orElseThrow(() -> new CupomException("Cupom não encontrado."));
		if (id == null) {
			String cod = normalizar(codigo);
			if (!CODIGO.matcher(cod).matches()) {
				throw new CupomException("O código deve ter de 3 a 30 letras, números, - ou _ (ex.: PARCEIRO10).");
			}
			if (cupons.existsByCodigo(cod)) throw new CupomException("Já existe um cupom com o código " + cod + ".");
			c.setCodigo(cod);
		}
		String t = Cupom.VALOR.equals(tipo) ? Cupom.VALOR : Cupom.PERCENTUAL;
		if (valor == null || valor.signum() <= 0) throw new CupomException("Informe o valor do desconto.");
		if (Cupom.PERCENTUAL.equals(t) && valor.compareTo(BigDecimal.valueOf(90)) > 0) {
			throw new CupomException("O desconto percentual pode ser de no máximo 90%.");
		}
		if (Cupom.VALOR.equals(t) && valor.compareTo(BigDecimal.valueOf(5000)) > 0) {
			throw new CupomException("O desconto em reais pode ser de no máximo R$ 5.000,00.");
		}
		if (minimoPedido != null && minimoPedido.signum() < 0) throw new CupomException("O valor mínimo não pode ser negativo.");
		if (validoDe != null && validoAte != null && validoAte.isBefore(validoDe)) {
			throw new CupomException("A data final é anterior à data inicial.");
		}
		if ((limiteUsos != null && limiteUsos < 1) || (limitePorCliente != null && limitePorCliente < 1)) {
			throw new CupomException("Os limites de uso precisam ser de pelo menos 1 (ou deixe em branco para sem limite).");
		}
		if (comissaoPercentual != null && (comissaoPercentual.signum() < 0 || comissaoPercentual.compareTo(BigDecimal.valueOf(100)) > 0)) {
			throw new CupomException("A comissão deve ficar entre 0% e 100%.");
		}
		c.setParceiro(limitar(parceiro, 80));
		c.setDescricao(limitar(descricao, 200));
		c.setTipo(t);
		c.setValor(valor.setScale(2, RoundingMode.HALF_UP));
		c.setMinimoPedido(minimoPedido == null || minimoPedido.signum() == 0 ? null : minimoPedido.setScale(2, RoundingMode.HALF_UP));
		c.setValidoDe(validoDe);
		c.setValidoAte(validoAte);
		c.setLimiteUsos(limiteUsos);
		c.setLimitePorCliente(limitePorCliente);
		c.setComissaoPercentual(comissaoPercentual == null ? null : comissaoPercentual.setScale(2, RoundingMode.HALF_UP));
		c.setAtivo(ativo);
		return cupons.save(c);
	}

	@Transactional
	public void alternarAtivo(Long id) {
		Cupom c = cupons.findById(id).orElseThrow(() -> new CupomException("Cupom não encontrado."));
		c.setAtivo(!c.isAtivo());
		cupons.save(c);
	}

	// ---------------------------------------------------------------- relatório

	/** Uma linha por cupom (inclusive os nunca usados), opcionalmente só com pedidos feitos entre as datas. */
	@Transactional(readOnly = true)
	public List<Resumo> relatorio(LocalDate de, LocalDate ate) {
		Map<String, List<Pedido>> porCodigo = pedidos.findAllByCupomCodigoIsNotNull().stream()
				.filter(p -> dentro(p, de, ate))
				.collect(Collectors.groupingBy(Pedido::getCupomCodigo, LinkedHashMap::new, Collectors.toList()));
		return cupons.findAllByOrderByCriadoEmDesc().stream()
				.map(c -> resumir(c, porCodigo.getOrDefault(c.getCodigo(), List.of())))
				.sorted(Comparator.comparingLong(Resumo::usos).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public Resumo resumoDe(Cupom c, LocalDate de, LocalDate ate) {
		return resumir(c, pedidos.findAllByCupomCodigoOrderByCriadoEmDesc(c.getCodigo()).stream().filter(p -> dentro(p, de, ate)).toList());
	}

	@Transactional(readOnly = true)
	public List<Pedido> pedidosDo(Cupom c, LocalDate de, LocalDate ate) {
		return pedidos.findAllByCupomCodigoOrderByCriadoEmDesc(c.getCodigo()).stream().filter(p -> dentro(p, de, ate)).toList();
	}

	static Resumo resumir(Cupom c, List<Pedido> lista) {
		long cancelados = lista.stream().filter(p -> p.getStatus() == StatusPedido.CANCELADO).count();
		List<Pedido> validos = lista.stream().filter(p -> p.getStatus() != StatusPedido.CANCELADO).toList();
		List<Pedido> pagos = validos.stream().filter(p -> pago(p.getStatus())).toList();
		BigDecimal vendas = pagos.stream().map(Pedido::getTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal desconto = validos.stream().map(Pedido::getDescontoCupomOuZero).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal comissao = c.getComissaoPercentual() == null ? BigDecimal.ZERO
				: vendas.multiply(c.getComissaoPercentual()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
		long clientes = validos.stream().map(p -> p.getUsuario() == null ? null : p.getUsuario().getId())
				.filter(Objects::nonNull).distinct().count();
		LocalDateTime ultimo = validos.stream().map(Pedido::getCriadoEm).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
		return new Resumo(c, validos.size(), pagos.size(), cancelados, clientes, vendas.setScale(2, RoundingMode.HALF_UP),
				desconto.setScale(2, RoundingMode.HALF_UP), comissao, ultimo);
	}

	private static boolean dentro(Pedido p, LocalDate de, LocalDate ate) {
		if (p.getCriadoEm() == null) return de == null && ate == null;
		LocalDate dia = p.getCriadoEm().toLocalDate();
		return (de == null || !dia.isBefore(de)) && (ate == null || !dia.isAfter(ate));
	}

	private static String limitar(String s, int max) {
		if (s == null || s.isBlank()) return null;
		String t = s.trim();
		return t.length() > max ? t.substring(0, max) : t;
	}
}
