package com.example.nazomocambique.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.ui.Model;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriUtils;

import com.example.nazomocambique.model.NotaFiscal;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.service.CodigoPedido;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.EmissorSimulado;
import com.example.nazomocambique.service.NotaFiscalException;
import com.example.nazomocambique.service.NotaFiscalService;

/**
 * Nota fiscal (NF-e) dos pedidos.
 * <ul>
 * <li>ADMIN (rota /admin/** já exige ADMIN e CSRF; o @PreAuthorize repete a regra): emitir, atualizar situação,
 * cancelar e abrir DANFE/XML;</li>
 * <li>Cliente: abrir o DANFE da nota AUTORIZADA do próprio pedido.</li>
 * </ul>
 */
@Controller
public class NotaFiscalController {

	private final NotaFiscalService notaService;
	private final ContaService contaService;

	public NotaFiscalController(NotaFiscalService notaService, ContaService contaService) {
		this.notaService = notaService;
		this.contaService = contaService;
	}

	@PostMapping("/admin/pedidos/{codigo}/nota-fiscal")
	@PreAuthorize("hasRole('ADMIN')")
	public String emitir(@PathVariable String codigo, Principal principal, RedirectAttributes redirect) {
		return executar(codigo, redirect, () -> {
			NotaFiscal n = notaService.emitir(codigo, responsavel(principal), principal.getName());
			redirect.addFlashAttribute("sucesso", "Nota enviada para autorização. Situação: " + n.getStatus().getRotulo() + ".");
		});
	}

	@PostMapping("/admin/pedidos/{codigo}/nota-fiscal/atualizar")
	@PreAuthorize("hasRole('ADMIN')")
	public String atualizar(@PathVariable String codigo, Principal principal, RedirectAttributes redirect) {
		return executar(codigo, redirect, () -> {
			NotaFiscal n = notaService.atualizar(codigo, responsavel(principal), principal.getName());
			redirect.addFlashAttribute("sucesso", "Situação da nota: " + n.getStatus().getRotulo() + ".");
		});
	}

	@PostMapping("/admin/pedidos/{codigo}/nota-fiscal/cancelar")
	@PreAuthorize("hasRole('ADMIN')")
	public String cancelar(@PathVariable String codigo, @RequestParam(required = false) String justificativa,
			Principal principal, RedirectAttributes redirect) {
		return executar(codigo, redirect, () -> {
			notaService.cancelar(codigo, justificativa, responsavel(principal), principal.getName());
			redirect.addFlashAttribute("sucesso", "Nota fiscal cancelada.");
		});
	}

	/** DANFE (PDF) da nota, para o admin. */
	@GetMapping("/admin/pedidos/{codigo}/nota-fiscal/danfe")
	@PreAuthorize("hasRole('ADMIN')")
	public String danfeAdmin(@PathVariable String codigo) {
		String url = notaService.doPedido(codigo).filter(NotaFiscal::isAutorizada).map(NotaFiscal::getUrlDanfe).orElse(null);
		if (EmissorSimulado.DANFE_SIMULADA.equals(url)) {
			return "redirect:/admin/pedidos/" + UriUtils.encodePathSegment(CodigoPedido.normalizar(codigo), "UTF-8") + "/nota-fiscal/simulada";
		}
		return redirecionarPara(url);
	}

	/** DANFE SIMULADA (fiscal.ambiente=simulado): página da loja, sem valor fiscal. */
	@GetMapping("/admin/pedidos/{codigo}/nota-fiscal/simulada")
	@PreAuthorize("hasRole('ADMIN')")
	public String simuladaAdmin(@PathVariable String codigo, Model model) {
		model.addAttribute("nota", notaService.simuladaDoPedido(codigo)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nota fiscal não disponível.")));
		return "nota-simulada";
	}

	@GetMapping("/pedido/{id}/nota-fiscal/simulada")
	public String simuladaCliente(@PathVariable Long id, Principal principal, Model model) {
		Usuario u = contaService.buscarPorUsername(principal.getName())
				.orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado."));
		model.addAttribute("nota", notaService.simuladaDoCliente(id, u.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nota fiscal não disponível.")));
		return "nota-simulada";
	}

	/** XML da nota, para o admin (o contador costuma pedir). */
	@GetMapping("/admin/pedidos/{codigo}/nota-fiscal/xml")
	@PreAuthorize("hasRole('ADMIN')")
	public String xmlAdmin(@PathVariable String codigo) {
		return redirecionarPara(notaService.doPedido(codigo).filter(NotaFiscal::isAutorizada).map(NotaFiscal::getUrlXml).orElse(null));
	}

	/** DANFE da nota autorizada do próprio pedido do cliente (a rota /pedido/** já exige login). */
	@GetMapping("/pedido/{id}/nota-fiscal/danfe")
	public String danfeCliente(@PathVariable Long id, Principal principal) {
		Usuario u = contaService.buscarPorUsername(principal.getName())
				.orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado."));
		String url = notaService.doCliente(id, u.getId()).map(NotaFiscal::getUrlDanfe).orElse(null);
		if (EmissorSimulado.DANFE_SIMULADA.equals(url)) {
			return "redirect:/pedido/" + id + "/nota-fiscal/simulada";
		}
		return redirecionarPara(url);
	}

	private static String redirecionarPara(String url) {
		if (url == null || !url.startsWith("https://")) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nota fiscal não disponível.");
		}
		return "redirect:" + url;
	}

	private String executar(String codigo, RedirectAttributes redirect, Runnable acao) {
		String normalizado = CodigoPedido.normalizar(codigo);
		try {
			acao.run();
		} catch (NotaFiscalException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		return "redirect:/admin/pedidos/" + UriUtils.encodePathSegment(normalizado, "UTF-8");
	}

	private String responsavel(Principal principal) {
		return contaService.buscarPorUsername(principal.getName())
				.map(u -> u.getNome() != null && !u.getNome().isBlank() ? u.getNome() : u.getUsername())
				.orElse(principal.getName());
	}
}
