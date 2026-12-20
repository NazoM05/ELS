package com.example.nazomocambique.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.example.nazomocambique.model.CartaoSalvo;
import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.DadosEntrega;
import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.FormaPagamento;
import com.example.nazomocambique.model.ItemCarrinho;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.service.CartaoRecusadoException;
import com.example.nazomocambique.service.CartaoSalvoService;
import com.example.nazomocambique.service.CheckoutException;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.EnderecoService;
import com.example.nazomocambique.service.PagamentoIndisponivelException;
import com.example.nazomocambique.service.PagamentoAsaasService;
import com.example.nazomocambique.service.PedidoService;

/**
 * Finalização da compra (exige login). O carrinho fica no navegador (localStorage); o botão
 * "Finalizar compra" abre /checkout?item=id:tamanho:quantidade&item=... e o servidor confere
 * cada item com o banco antes de mostrar o resumo e de gravar o pedido.
 */
@Controller
public class CheckoutController {

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.CarrinhoContaService carrinhoConta;


	private static final Logger log = LoggerFactory.getLogger(CheckoutController.class);

	private final PedidoService pedidoService;
	private final ContaService contaService;
	private final PagamentoAsaasService pagamentoService;
	private final com.example.nazomocambique.service.CarteiraService carteiraService;
	private final com.example.nazomocambique.service.NotaFiscalService notaFiscalService;
	private final CartaoSalvoService cartaoSalvoService;
	private final EnderecoService enderecoService;
	private final com.example.nazomocambique.service.FreteService freteService;

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.DevolucaoService devolucaoService;

	public CheckoutController(PedidoService pedidoService, ContaService contaService,
			PagamentoAsaasService pagamentoService, com.example.nazomocambique.service.CarteiraService carteiraService,
			com.example.nazomocambique.service.NotaFiscalService notaFiscalService, CartaoSalvoService cartaoSalvoService,
			EnderecoService enderecoService, com.example.nazomocambique.service.FreteService freteService) {
		this.freteService = freteService;
		this.enderecoService = enderecoService;
		this.pedidoService = pedidoService;
		this.contaService = contaService;
		this.pagamentoService = pagamentoService;
		this.carteiraService = carteiraService;
		this.notaFiscalService = notaFiscalService;
		this.cartaoSalvoService = cartaoSalvoService;
	}

	@ModelAttribute("formasPagamento")
	public FormaPagamento[] formasPagamento() {
		return FormaPagamento.values();
	}

	/** Endereços salvos no perfil, para a lista "Entregar em" (o padrão primeiro; ele já vem preenchido nos campos). */
	@ModelAttribute("enderecosSalvos")
	public List<EnderecoUsuario> enderecosSalvos(Principal principal) {
		if (principal == null) {
			return List.of();
		}
		return contaService.buscarPorUsername(principal.getName())
				.map(u -> enderecoService.listar(u.getId())).orElse(List.of());
	}

	/** Com o limite atingido, a caixa "Salvar este endereço" não aparece. */
	@ModelAttribute("limiteEnderecos")
	public int limiteEnderecos() {
		return EnderecoService.LIMITE;
	}

	@ModelAttribute("cartoesLimite")
	public int cartoesLimite() {
		return CartaoSalvoService.LIMITE;
	}

	@ModelAttribute("ufs")
	public List<String> ufs() {
		return List.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA", "PB",
				"PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");
	}

	@GetMapping("/checkout")
	public String checkout(@RequestParam(name = "item", required = false) List<String> item,
			@RequestParam(name = "cupom", required = false) String cupom, Principal principal, Model model) {
		if (!freteService.plano().temCheckout()) {
			return "redirect:/home"; // plano Vitrine: o pedido sai pelo WhatsApp, não pelo site
		}
		Usuario usuario = usuarioLogado(principal);
		DadosEntrega dados = new DadosEntrega();
		dados.setNome(usuario.getNome() == null ? "" : usuario.getNome());
		dados.setCpf(usuario.getCpf() == null ? "" : usuario.getCpf());
		dados.setTelefone(usuario.getTelefone() == null ? "" : usuario.getTelefone());
		dados.setCep(usuario.getCep() == null ? "" : usuario.getCep());
		dados.setEndereco(usuario.getEndereco() == null ? "" : usuario.getEndereco());
		dados.setNumero(usuario.getNumero() == null ? "" : usuario.getNumero());
		dados.setComplemento(usuario.getComplemento() == null ? "" : usuario.getComplemento());
		dados.setBairro(usuario.getBairro() == null ? "" : usuario.getBairro());
		dados.setCidade(usuario.getCidade() == null ? "" : usuario.getCidade());
		dados.setUf(usuario.getUf() == null ? "" : usuario.getUf());
		dados.setServicoFrete(usuario.getServicoFretePreferido() == null ? "" : usuario.getServicoFretePreferido());
		dados.setFormaPagamento(FormaPagamento.PIX.name());

		model.addAttribute("dados", dados);
		model.addAttribute("erros", Map.of());
		model.addAttribute("mensagens", List.of());
		var resumo = pedidoService.montarResumo(PedidoService.lerItens(item), dados);
		model.addAttribute("resumo", resumo);
		model.addAttribute("saldoCarteira", carteiraService.saldo(usuario.getId()));
		cupomNaTela(model, cupom, usuario.getId(), resumo);
		// Só no GET a página pode se recarregar sozinha com o carrinho do navegador
		model.addAttribute("sincronizarCarrinho", item == null || item.isEmpty());
		freteNaTela(model);
		cartoesNaTela(model, usuario, null);
		return "checkout";
	}

	@PostMapping("/checkout")
	public String finalizar(@RequestParam(name = "item", required = false) List<String> item,
			@ModelAttribute("dados") DadosEntrega dados, @RequestParam(name="usarCashback", defaultValue="false") boolean usarCashback,
			@RequestParam(name = "cartaoNome", required = false) String cartaoNome,
			@RequestParam(name = "cartaoNumero", required = false) String cartaoNumero,
			@RequestParam(name = "cartaoValidade", required = false) String cartaoValidade,
			@RequestParam(name = "cartaoCvv", required = false) String cartaoCvv,
			@RequestParam(name = "cartaoSalvoId", required = false) String cartaoSalvoId,
			@RequestParam(name = "cupom", required = false) String cupom,
			@RequestParam(name = "parcelas", required = false) String parcelas,
			@RequestParam(name = "salvarEndereco", defaultValue = "false") boolean salvarEndereco,
			@RequestParam(name = "salvarCartao", defaultValue = "false") boolean salvarCartao,
			HttpServletRequest request, RedirectAttributes redirect, Principal principal, Model model) {
		if (!freteService.plano().temCheckout()) {
			return "redirect:/home";
		}
		int vezes = lerParcelas(parcelas);
		Usuario usuario = usuarioLogado(principal);
		List<ItemCarrinho> itens = PedidoService.lerItens(item);
		// Cartão: confere os campos ANTES de gravar o pedido (cartão com erro de digitação não reserva estoque à toa).
		// Os dados do cartão ficam só nesta variável: não vão para o modelo, então a tela nunca os devolve.
		DadosCartao cartao = null;
		// Cartão salvo na carteira: só o id vem da tela; o servidor busca pelo dono e confere a validade
		CartaoSalvo cartaoSalvo = null;
		if (pagamentoService.disponivel() && FormaPagamento.CARTAO == FormaPagamento.deTexto(dados.getFormaPagamento())) {
			Long idSalvo = lerIdCartao(cartaoSalvoId);
			if (idSalvo != null) {
				cartaoSalvo = cartaoSalvoService.buscar(usuario.getId(), idSalvo).filter(c -> !c.isVencido()).orElse(null);
				if (cartaoSalvo == null) {
					model.addAttribute("erros", Map.of("cartaoSalvo", "Este cartão não está mais disponível ou está vencido. Escolha outro cartão."));
					model.addAttribute("mensagens", List.of("Escolha outro cartão ou digite os dados de um novo."));
					var resumoCartao = pedidoService.montarResumo(itens, dados);
					model.addAttribute("resumo", resumoCartao);
					model.addAttribute("saldoCarteira", carteiraService.saldo(usuario.getId()));
					cupomNaTela(model, cupom, usuario.getId(), resumoCartao);
					model.addAttribute("sincronizarCarrinho", false);
					freteNaTela(model);
					cartoesNaTela(model, usuario, "novo");
					return "checkout";
				}
			} else {
				cartao = DadosCartao.deFormulario(cartaoNome, cartaoNumero, cartaoValidade, cartaoCvv);
				Map<String, String> errosCartao = cartao.validar();
				if (!errosCartao.isEmpty()) {
					model.addAttribute("erros", errosCartao);
					model.addAttribute("mensagens", List.of("Confira os dados do cartão e digite-os novamente."));
					var resumoCartao = pedidoService.montarResumo(itens, dados);
					model.addAttribute("resumo", resumoCartao);
					model.addAttribute("saldoCarteira", carteiraService.saldo(usuario.getId()));
					cupomNaTela(model, cupom, usuario.getId(), resumoCartao);
					model.addAttribute("sincronizarCarrinho", false);
					freteNaTela(model);
					cartoesNaTela(model, usuario, "novo");
					return "checkout";
				}
			}
		}
		try {
			Pedido pedido = pedidoService.finalizar(usuario.getId(), dados, itens, usarCashback, cupom);
			// "Salvar este endereço": só depois do pedido aceito, qualquer forma de pagamento. Falha aqui nunca derruba a compra.
			if (salvarEndereco) {
				try {
					if (enderecoService.salvarDoCheckout(usuario.getId(), dados)) {
						redirect.addFlashAttribute("enderecoSalvoAviso", "Endereço salvo em Meu perfil para as próximas compras.");
					}
				} catch (RuntimeException e) {
					log.warn("Pedido {} gravado, mas o endereço não foi salvo no perfil: {}", pedido.getCodigo(), e.getMessage());
				}
			}
			if (carrinhoConta != null) {
				carrinhoConta.limpar(usuario.getId()); // a compra saiu: o carrinho da conta zera (em todos os aparelhos)
			}
			// O pedido já está gravado. Se o Pix falhar, a tela do pedido oferece "Gerar Pix" de novo.
			if (pagamentoService.disponivel()) {
				try {
					if (pedido.getFormaPagamento() == FormaPagamento.PIX) {
						pagamentoService.gerarPix(pedido.getId(), usuario.getId());
					} else if (pedido.getFormaPagamento() == FormaPagamento.CARTAO) {
						// Cartão recusado: o pedido já existe e segue aguardando; a tela do pedido mostra o motivo e o formulário.
						contarTentativaCartao(usuario.getId(), request);
						if (cartaoSalvo != null) {
							pagamentoService.pagarComCartaoSalvo(pedido.getId(), usuario.getId(), cartaoSalvo.getId(), ipDoCliente(request), vezes);
						} else {
							pagamentoService.pagarComCartao(pedido.getId(), usuario.getId(), cartao, ipDoCliente(request), vezes);
							// "Salvar este cartão": só depois do pagamento aceito pelo Asaas. Falha aqui não mexe no pedido.
							if (salvarCartao) {
								salvarCartaoNaCarteira(usuario.getId(), cartao, dados, ipDoCliente(request), redirect);
							}
						}
					} else if (pedido.getFormaPagamento() == FormaPagamento.BOLETO) {
						pagamentoService.gerarCobrancaHospedada(pedido.getId(), usuario.getId());
					}
				} catch (CartaoRecusadoException e) {
					redirect.addFlashAttribute("cartaoMensagem", e.getMessage());
					return "redirect:/pedido/" + pedido.getId() + "?novo=1&pagamento=recusado";
				} catch (RuntimeException e) {
					log.warn("Pedido {} gravado, mas a cobrança {} não foi gerada: {}", pedido.getCodigo(), pedido.getFormaPagamento(), e.getMessage(), e);
					if (e instanceof com.example.nazomocambique.service.PagamentoIndisponivelException) {
						redirect.addFlashAttribute("pagamentoMensagem", e.getMessage());
					}
					return "redirect:/pedido/" + pedido.getId() + "?novo=1&pagamento=erro";
				}
			}
			return "redirect:/pedido/" + pedido.getId() + "?novo=1";
		} catch (CheckoutException e) {
			model.addAttribute("erros", e.getErrosCampos());
			model.addAttribute("mensagens", e.getMensagens());
			var resumo = pedidoService.montarResumo(itens, dados);
			model.addAttribute("resumo", resumo);
			model.addAttribute("saldoCarteira", carteiraService.saldo(usuario.getId()));
			cupomNaTela(model, cupom, usuario.getId(), resumo);
			model.addAttribute("sincronizarCarrinho", false);
			freteNaTela(model);
			cartoesNaTela(model, usuario, cartaoSalvo != null ? String.valueOf(cartaoSalvo.getId()) : null);
			return "checkout";
		}
	}

	@GetMapping("/pedido/{id}")
	public String pedido(@PathVariable Long id, @RequestParam(required = false) String novo,
			@RequestParam(required = false) String pix, @RequestParam(required = false) String pagamento, Principal principal, Model model) {
		Usuario usuario = usuarioLogado(principal);
		pagamentoService.sincronizarPedido(id, usuario.getId());
		Pedido pedido = pedidoService.buscarDoUsuario(id, usuario.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado."));
		model.addAttribute("pedido", pedido);
		model.addAttribute("pedidoNovo", novo != null);
		model.addAttribute("pixDisponivel", pagamentoService.disponivel());
		model.addAttribute("pixErro", pix != null);
		model.addAttribute("pagamentoErro", pagamento != null);
		model.addAttribute("asaasDisponivel", pagamentoService.disponivel());
		String qrImagem = null;
		if (pedido.isPixAtivo()) {
			try {
				qrImagem = com.example.nazomocambique.service.QrCode.codificar(pedido.getPixCopiaECola()).paraDataUri(4);
			} catch (RuntimeException e) {
				log.warn("Não foi possível desenhar o QR Code do pedido {}: {}", pedido.getCodigo(), e.getMessage());
			}
		}
		model.addAttribute("pixQrImagem", qrImagem);
		model.addAttribute("notaFiscalDisponivel", notaFiscalService.doCliente(id, usuario.getId())
				.map(n -> n.getUrlDanfe() != null && !n.getUrlDanfe().isBlank()).orElse(false));
		if (devolucaoService != null) {
			model.addAttribute("devolucoes", devolucaoService.doPedido(id));
			model.addAttribute("opcoesDevolucao", devolucaoService.opcoes(id, usuario.getId()));
		}
		// QR Code Pix estático com o total do pedido. Com o Asaas ligado vale o Pix do gateway (confirmação automática).
		return "pedido";
	}

	/** (Re)gera o Pix do pedido, por exemplo quando o anterior venceu ou quando o Asaas estava fora do ar. */
	@PostMapping("/pedido/{id}/pix")
	public String gerarPix(@PathVariable Long id, Principal principal) {
		Usuario usuario = usuarioLogado(principal);
		try {
			pagamentoService.gerarPix(id, usuario.getId());
			return "redirect:/pedido/" + id;
		} catch (RuntimeException e) {
			log.error("PIX_DIAGNOSTICO: falha ao gerar Pix do pedido {}. Causa: {}", id, e.getMessage(), e);
			return "redirect:/pedido/" + id + "?pix=erro";
		}
	}

	/** (Re)gera a fatura de cartão ou o boleto de um pedido ainda pendente. */
	@PostMapping("/pedido/{id}/cobranca")
	public String gerarCobranca(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
		Usuario usuario = usuarioLogado(principal);
		try {
			pagamentoService.gerarCobrancaHospedada(id, usuario.getId());
			return "redirect:/pedido/" + id;
		} catch (RuntimeException e) {
			log.error("Falha ao gerar cobrança do pedido {}: {}", id, e.getMessage(), e);
			if (e instanceof com.example.nazomocambique.service.PagamentoIndisponivelException) {
				redirect.addFlashAttribute("pagamentoMensagem", e.getMessage());
			}
			return "redirect:/pedido/" + id + "?pagamento=erro";
		}
	}

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.RecursosService recursosService;
	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.securityconfig.LimiteCartao limiteCartao;

	/** Conta a tentativa com cartão (freio contra teste de cartões roubados). */
	private void contarTentativaCartao(Long usuarioId, HttpServletRequest request) {
		if (limiteCartao != null) limiteCartao.registrar(usuarioId, request.getRemoteAddr());
	}

	/** Guarda na carteira o cartão usado no checkout; o resultado vira um aviso na tela do pedido. */
	private void salvarCartaoNaCarteira(Long usuarioId, DadosCartao cartao, DadosEntrega dados, String ip, RedirectAttributes redirect) {
		try {
			if (limiteCartao != null) limiteCartao.registrar(usuarioId, ip);
			cartaoSalvoService.adicionar(usuarioId, cartao, false, ip, dados);
			redirect.addFlashAttribute("cartaoSalvoAviso", "Cartão salvo na sua carteira para as próximas compras.");
		} catch (com.example.nazomocambique.service.CartaoSalvoException
				| com.example.nazomocambique.service.PagamentoIndisponivelException e) { // inclui CartaoRecusadoException
			redirect.addFlashAttribute("cartaoSalvoAviso", "O pagamento foi feito, mas o cartão não foi salvo: " + e.getMessage());
		} catch (RuntimeException e) {
			log.warn("Cartão do checkout não foi salvo na carteira da conta {}: {}", usuarioId, e.getMessage());
			redirect.addFlashAttribute("cartaoSalvoAviso", "O pagamento foi feito, mas o cartão não foi salvo. Tente pela sua carteira.");
		}
	}

	/** Vezes no cartão vindas da tela (1 quando ausente ou inválido; o serviço confere contra as opções da loja). */
	static int lerParcelas(String parcelas) {
		if (parcelas == null || parcelas.isBlank()) return 1;
		try {
			return Math.max(1, Math.min(com.example.nazomocambique.model.Recursos.PARCELAS_MAX, Integer.parseInt(parcelas.trim())));
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	/**
	 * Opções de parcelas para o total que está na tela do checkout (o total muda com frete, cupom e cashback).
	 * Só calcula a partir do valor: não lê nem grava nada do cliente.
	 */
	@GetMapping(value = "/checkout/parcelas", produces = "application/json")
	@org.springframework.web.bind.annotation.ResponseBody
	public List<Map<String, Object>> opcoesParcelas(@RequestParam(defaultValue = "0") String valor) {
		java.math.BigDecimal v;
		try {
			v = new java.math.BigDecimal(valor.trim());
		} catch (NumberFormatException e) {
			return List.of();
		}
		if (v.signum() <= 0 || v.compareTo(new java.math.BigDecimal("1000000")) > 0) return List.of();
		var recursos = recursosService == null ? com.example.nazomocambique.model.Recursos.padrao() : recursosService.obter();
		return recursos.opcoesParcelamento(v).stream()
				.<Map<String, Object>>map(o -> Map.of("vezes", o.vezes(), "rotulo", o.rotulo(), "comJuros", o.comJuros()))
				.toList();
	}

	/** Paga com cartão um pedido ainda pendente (cartão recusado antes, outro cartão, ou Asaas fora do ar na confirmação). */
	@PostMapping("/pedido/{id}/cartao")
	public String pagarComCartao(@PathVariable Long id,
			@RequestParam(name = "cartaoNome", required = false) String cartaoNome,
			@RequestParam(name = "cartaoNumero", required = false) String cartaoNumero,
			@RequestParam(name = "cartaoValidade", required = false) String cartaoValidade,
			@RequestParam(name = "cartaoCvv", required = false) String cartaoCvv,
			@RequestParam(name = "parcelas", required = false) String parcelas,
			HttpServletRequest request, RedirectAttributes redirect, Principal principal) {
		Usuario usuario = usuarioLogado(principal);
		DadosCartao cartao = DadosCartao.deFormulario(cartaoNome, cartaoNumero, cartaoValidade, cartaoCvv);
		Map<String, String> erros = cartao.validar();
		if (!erros.isEmpty()) {
			redirect.addFlashAttribute("cartaoMensagem", "Confira os dados do cartão: " + String.join(" ", erros.values()));
			return "redirect:/pedido/" + id + "?pagamento=recusado";
		}
		try {
			contarTentativaCartao(usuario.getId(), request);
			pagamentoService.pagarComCartao(id, usuario.getId(), cartao, ipDoCliente(request), lerParcelas(parcelas));
			return "redirect:/pedido/" + id;
		} catch (CartaoRecusadoException e) {
			redirect.addFlashAttribute("cartaoMensagem", e.getMessage());
			return "redirect:/pedido/" + id + "?pagamento=recusado";
		} catch (RuntimeException e) {
			// Não loga a mensagem completa de causas HTTP com corpo: só o tipo e o pedido (nada de cartão aqui, mas por cautela).
			log.warn("Falha ao pagar com cartão o pedido {}: {}", id, e.getMessage());
			redirect.addFlashAttribute("cartaoMensagem", e.getMessage());
			return "redirect:/pedido/" + id + "?pagamento=erro";
		}
	}

	/** Cliente pede troca, desistência ou defeito de um pedido entregue. */
	@PostMapping("/pedido/{id}/devolucao")
	public String solicitarDevolucao(@PathVariable Long id, @RequestParam(defaultValue = "") String tipo,
			@RequestParam(defaultValue = "") String motivo, Principal principal, RedirectAttributes redirect) {
		Usuario usuario = usuarioLogado(principal);
		try {
			devolucaoService.solicitar(id, usuario.getId(), tipo, motivo);
			redirect.addFlashAttribute("devolucaoSucesso", "Solicitação enviada. A equipe responde por aqui e por e-mail.");
		} catch (com.example.nazomocambique.service.DevolucaoService.DevolucaoException e) {
			redirect.addFlashAttribute("devolucaoErro", e.getMessage());
		}
		return "redirect:/pedido/" + id + "#devolucao";
	}

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.service.CupomService cupomService;

	/** Prévia do cupom no resumo: código aceito e desconto, ou o motivo de não valer. O servidor confere de novo ao confirmar. */
	private void cupomNaTela(Model model, String cupom, Long usuarioId, com.example.nazomocambique.model.ResumoCheckout resumo) {
		java.math.BigDecimal desconto = java.math.BigDecimal.ZERO;
		String codigo = com.example.nazomocambique.service.CupomService.normalizar(cupom);
		if (!codigo.isEmpty() && cupomService != null) {
			try {
				var ap = cupomService.conferir(codigo, usuarioId, resumo.getSubtotal(), resumo.getSubtotalSemPromocao());
				desconto = ap.desconto();
				model.addAttribute("cupomDescricao", ap.descricao());
			} catch (com.example.nazomocambique.service.CupomService.CupomException e) {
				model.addAttribute("cupomErro", e.getMessage());
				codigo = "";
			}
		}
		model.addAttribute("cupomLigado", cupomService != null && cupomService.ligado());
		model.addAttribute("cupomCodigo", codigo);
		model.addAttribute("cupomDesconto", desconto);
		model.addAttribute("cupomDigitado", cupom == null ? "" : cupom.trim());
	}

	/** IP do comprador, exigido pelo Asaas no pagamento com cartão (antifraude). Atrás de proxy usa X-Forwarded-For. */
	static String ipDoCliente(HttpServletRequest request) {
		String encaminhado = request.getHeader("X-Forwarded-For");
		if (encaminhado != null && !encaminhado.isBlank()) {
			String primeiro = encaminhado.split(",")[0].trim();
			if (primeiro.matches("^[0-9a-fA-F:.]{3,45}$")) { // só formato de IP (v4 ou v6); qualquer outra coisa é ignorada
				return primeiro;
			}
		}
		return request.getRemoteAddr();
	}

	/** Consultado pela tela do pedido a cada poucos segundos: quando o Pix é pago, a página se atualiza sozinha. */
	@GetMapping("/pedido/{id}/status")
	@ResponseBody
	public Map<String, String> statusDoPedido(@PathVariable Long id, Principal principal) {
		Usuario usuario = usuarioLogado(principal);
		// Plano B do webhook: se o aviso do Asaas não chegou, confere o pagamento direto na API (no máx. 1x a cada 15 s)
		pagamentoService.sincronizarPedido(id, usuario.getId());
		Pedido pedido = pedidoService.buscarDoUsuario(id, usuario.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado."));
		return Map.of("status", pedido.getStatus().name());
	}

	/** "novo" (ou qualquer texto não numérico) = digitar outro cartão; número = id de um cartão da carteira. */
	private static Long lerIdCartao(String texto) {
		if (texto == null || !texto.trim().matches("^\\d{1,18}$")) {
			return null;
		}
		return Long.valueOf(texto.trim());
	}

	/**
	 * Cartões da carteira para a tela. A seleção inicial é o cartão padrão (se não estiver vencido); sem cartão padrão
	 * utilizável, a tela abre pedindo os dados de um cartão novo. "selecionado" repete a escolha do cliente ao reabrir
	 * a página com erro ("novo" ou o id do cartão).
	 */
	private void cartoesNaTela(Model model, Usuario usuario, String selecionado) {
		List<CartaoSalvo> cartoes = cartaoSalvoService.listar(usuario.getId());
		String escolhido = selecionado;
		if (escolhido == null) {
			escolhido = cartoes.stream().filter(c -> c.isPadrao() && !c.isVencido()).map(c -> String.valueOf(c.getId()))
					.findFirst().orElse("novo");
		}
		model.addAttribute("cartoesSalvos", cartoes);
		model.addAttribute("cartaoSelecionado", escolhido);
		// Cartão salvo só é cobrado pelo Asaas: sem ele ligado a tela não oferece a lista
		model.addAttribute("cartoesDisponivel", pagamentoService.disponivel());
	}

	// Regras de frete para a tela recalcular frete e total ao trocar o estado (o servidor confere de novo ao confirmar)
	private void freteNaTela(Model model) {
		model.addAttribute("freteGratisSul", PedidoService.regrasFrete().gratisSul());
		model.addAttribute("freteGratisDemais", PedidoService.regrasFrete().gratisDemais());
		model.addAttribute("valorFrete", PedidoService.regrasFrete().valorPadrao());
		model.addAttribute("ufsSul", String.join(",", PedidoService.UFS_SUL));
	}

	private Usuario usuarioLogado(Principal principal) {
		return contaService.buscarPorUsername(principal.getName())
				.orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado."));
	}
}
