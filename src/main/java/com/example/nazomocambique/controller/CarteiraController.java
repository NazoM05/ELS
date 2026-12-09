package com.example.nazomocambique.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.DadosCartao;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.ConfiguracaoCashbackRepository;
import com.example.nazomocambique.service.CartaoRecusadoException;
import com.example.nazomocambique.service.CartaoSalvoException;
import com.example.nazomocambique.service.CartaoSalvoService;
import com.example.nazomocambique.service.CarteiraService;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.PagamentoIndisponivelException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Carteira do cliente: saldo de cashback (quando o cashback está ligado) e cartões de crédito salvos para o checkout.
 * Os cartões ficam disponíveis mesmo com o cashback desligado.
 */
@Controller
@org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
public class CarteiraController {

	private static final Logger log = LoggerFactory.getLogger(CarteiraController.class);

	private final CarteiraService carteira;
	private final ContaService conta;
	private final ConfiguracaoCashbackRepository cashbackRepo;
	private final CartaoSalvoService cartaoService;

	public CarteiraController(CarteiraService c, ContaService a, ConfiguracaoCashbackRepository r, CartaoSalvoService cartaoService) {
		carteira = c;
		conta = a;
		cashbackRepo = r;
		this.cartaoService = cartaoService;
	}

	@GetMapping("/carteira")
	public String carteira(Principal p, Authentication auth, Model m) {
		boolean admin = auth.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_ADMIN"));
		boolean cashbackAtivo = cashbackRepo.findById(1L).map(c -> c.isAtivo()).orElse(false);
		Usuario u = conta.buscarPorUsername(p.getName()).orElseThrow();
		boolean mostrarCashback = admin || cashbackAtivo;
		m.addAttribute("mostrarCashback", mostrarCashback);
		if (mostrarCashback) {
			m.addAttribute("saldo", carteira.saldo(u.getId()));
			m.addAttribute("movimentos", carteira.historico(u.getId()));
		}
		m.addAttribute("cartoes", cartaoService.listar(u.getId()));
		m.addAttribute("cartoesDisponivel", cartaoService.disponivel());
		m.addAttribute("cartoesLimite", CartaoSalvoService.LIMITE);
		// Erros do formulário de novo cartão chegam como flash (só mensagens: o cartão digitado nunca volta para a tela)
		if (!m.containsAttribute("erros")) {
			m.addAttribute("erros", Map.of());
		}
		return "carteira";
	}

	@org.springframework.beans.factory.annotation.Autowired(required = false)
	private com.example.nazomocambique.securityconfig.LimiteCartao limiteCartao;

	@PostMapping("/carteira/cartoes")
	public String adicionarCartao(@RequestParam(name = "cartaoNome", required = false) String cartaoNome,
			@RequestParam(name = "cartaoNumero", required = false) String cartaoNumero,
			@RequestParam(name = "cartaoValidade", required = false) String cartaoValidade,
			@RequestParam(name = "cartaoCvv", required = false) String cartaoCvv,
			@RequestParam(name = "definirPadrao", defaultValue = "false") boolean definirPadrao,
			HttpServletRequest request, RedirectAttributes redirect, Principal principal) {
		Usuario usuario = conta.buscarPorUsername(principal.getName()).orElseThrow();
		DadosCartao cartao = DadosCartao.deFormulario(cartaoNome, cartaoNumero, cartaoValidade, cartaoCvv);
		Map<String, String> erros = cartao.validar();
		if (!erros.isEmpty()) {
			redirect.addFlashAttribute("erros", erros);
			redirect.addFlashAttribute("cartaoErro", "Confira os dados do cartão e digite-os novamente.");
			return "redirect:/carteira#cartoes";
		}
		try {
			// Freio contra teste de cartões roubados: cada tentativa de guardar conta (recusadas também)
			if (limiteCartao != null) limiteCartao.registrar(usuario.getId(), request.getRemoteAddr());
			cartaoService.adicionar(usuario.getId(), cartao, definirPadrao, CheckoutController.ipDoCliente(request));
			redirect.addFlashAttribute("cartaoSucesso", "Cartão adicionado à sua carteira.");
		} catch (CartaoSalvoException | CartaoRecusadoException e) {
			redirect.addFlashAttribute("cartaoErro", e.getMessage());
		} catch (PagamentoIndisponivelException e) {
			// Sem número, validade nem CVV no log: só a mensagem segura
			log.warn("Não foi possível salvar cartão da conta {}: {}", usuario.getId(), e.getMessage());
			redirect.addFlashAttribute("cartaoErro", e.getMessage());
		} catch (org.springframework.dao.DataIntegrityViolationException e) {
			// Rede de segurança: gravação recusada pelo banco (cartão repetido) vira mensagem, nunca erro 500
			log.warn("Cartão da conta {} recusado pelo banco: {}", usuario.getId(), e.getMostSpecificCause().getMessage());
			redirect.addFlashAttribute("cartaoErro", "Este cartão já está salvo. Se ele não aparece na sua carteira, use outro cartão.");
		}
		return "redirect:/carteira#cartoes";
	}

	@PostMapping("/carteira/cartoes/{id}/padrao")
	public String definirPadrao(@PathVariable Long id, RedirectAttributes redirect, Principal principal) {
		Usuario usuario = conta.buscarPorUsername(principal.getName()).orElseThrow();
		try {
			cartaoService.definirPadrao(usuario.getId(), id);
			redirect.addFlashAttribute("cartaoSucesso", "Cartão padrão atualizado. Ele já vem selecionado no checkout.");
		} catch (CartaoSalvoException e) {
			redirect.addFlashAttribute("cartaoErro", e.getMessage());
		}
		return "redirect:/carteira#cartoes";
	}

	@PostMapping("/carteira/cartoes/{id}/remover")
	public String removerCartao(@PathVariable Long id, RedirectAttributes redirect, Principal principal) {
		Usuario usuario = conta.buscarPorUsername(principal.getName()).orElseThrow();
		try {
			cartaoService.remover(usuario.getId(), id);
			redirect.addFlashAttribute("cartaoSucesso", "Cartão removido da sua carteira.");
		} catch (CartaoSalvoException e) {
			redirect.addFlashAttribute("cartaoErro", e.getMessage());
		}
		return "redirect:/carteira#cartoes";
	}
}
