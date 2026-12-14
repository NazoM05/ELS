package com.example.nazomocambique.controller;

import java.security.Principal;
import java.util.Map;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.securityconfig.AcessoUsuario;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.EnderecoService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Criar conta (pública) e perfil do usuário logado (alterar e-mail e senha). */
@Controller
public class ContaController {

	private static final SecurityContextRepository REPOSITORIO_SESSAO = new HttpSessionSecurityContextRepository();

	private final ContaService contaService;
	private final EnderecoService enderecoService;

	private final com.example.nazomocambique.service.CarteiraService carteiraService;

	public ContaController(ContaService contaService, EnderecoService enderecoService,
			com.example.nazomocambique.service.CarteiraService carteiraService) {
		this.carteiraService = carteiraService;
		this.contaService = contaService;
		this.enderecoService = enderecoService;
	}

	// ---------------------------------------------------------------- criar conta

	@GetMapping("/criar-conta")
	public String criarContaForm(Model model) {
		model.addAttribute("erros", Map.of());
		return "criar-conta";
	}

	/** Cadastros por IP: 5 por hora (freia contas em massa para testar cartões ou descobrir e-mails cadastrados). */
	private final com.example.nazomocambique.securityconfig.LimitadorTentativas cadastrosPorIp =
			new com.example.nazomocambique.securityconfig.LimitadorTentativas(5, java.time.Duration.ofHours(1));

	@PostMapping("/criar-conta")
	public String criarConta(@RequestParam(defaultValue = "") String nome,
			@RequestParam(defaultValue = "") String email,
			@RequestParam(defaultValue = "") String senha,
			@RequestParam(defaultValue = "") String confirmarSenha,
			@RequestParam(defaultValue = "false") boolean aceiteTermos, HttpServletRequest request,
			HttpServletResponse response, Model model) {
		if (!cadastrosPorIp.registrar(request.getRemoteAddr())) {
			model.addAttribute("erros", Map.of("email", "Muitos cadastros seguidos a partir desta rede. Tente de novo mais tarde."));
			model.addAttribute("nome", nome.trim());
			model.addAttribute("email", email.trim());
			return "criar-conta";
		}

		Map<String, String> erros = contaService.cadastrar(nome, email, senha, confirmarSenha, aceiteTermos);
		if (!erros.isEmpty()) {
			// devolve o que foi digitado (menos as senhas) para a pessoa corrigir sem redigitar tudo
			model.addAttribute("erros", erros);
			model.addAttribute("nome", nome.trim());
			model.addAttribute("email", email.trim());
			return "criar-conta";
		}

		// Conta criada: já entra logada e vai direto para a home, sem passar pela tela de login
		Usuario criado = contaService.buscarPorUsername(ContaService.normalizarEmail(email)).orElse(null);
		if (criado == null) {
			return "redirect:/login?conta=criada";
		}
		if (request.getSession(false) != null) {
			request.changeSessionId(); // evita fixação de sessão
		}
		atualizarSessao(criado, request, response);
		return "redirect:/";
	}

	// ---------------------------------------------------------------- perfil

	@GetMapping("/perfil")
	public String perfil(Principal principal, Model model) {
		carregarPerfil(principal, model);
		return "perfil";
	}

	@PostMapping("/perfil/email")
	public String alterarEmail(Principal principal, @RequestParam(defaultValue = "") String novoEmail,
			@RequestParam(defaultValue = "") String senhaAtual, HttpServletRequest request,
			HttpServletResponse response, Model model, RedirectAttributes redirect) {

		Usuario usuario = usuarioLogado(principal);
		Map<String, String> erros = contaService.alterarEmail(usuario.getId(), senhaAtual, novoEmail);
		if (!erros.isEmpty()) {
			carregarPerfil(principal, model);
			model.addAttribute("errosEmail", erros);
			model.addAttribute("novoEmail", novoEmail.trim());
			return "perfil";
		}

		// O login do usuário mudou: a sessão atual precisa passar a usar o e-mail novo
		atualizarSessao(contaService.buscarPorId(usuario.getId()), request, response);
		redirect.addFlashAttribute("sucessoEmail", "E-mail atualizado com sucesso. Use o novo e-mail na próxima vez que entrar.");
		return "redirect:/perfil";
	}

	@PostMapping("/perfil/dados")
	public String alterarDados(Principal principal, @RequestParam(defaultValue = "") String nome,
			@RequestParam(defaultValue = "") String email, @RequestParam(defaultValue = "") String senhaAtual,
			@RequestParam(defaultValue = "") String cpf, @RequestParam(defaultValue = "") String dataNascimento,
			@RequestParam(defaultValue = "") String telefone,
			HttpServletRequest request, HttpServletResponse response, Model model, RedirectAttributes redirect) {

		Usuario usuario = usuarioLogado(principal);
		// Endereço não vem desta tela (fica em "Meus endereços"): null = não mexer
		ContaService.ResultadoPerfil resultado = contaService.atualizarPerfil(usuario.getId(),
				new ContaService.DadosPerfil(nome, email, senhaAtual, cpf, dataNascimento, telefone, null, null, null,
						null, null, null, null));
		if (!resultado.erros().isEmpty()) {
			carregarPerfil(principal, model);
			model.addAttribute("errosDados", resultado.erros());
			// devolve o que foi digitado (nunca a senha) para a pessoa corrigir sem redigitar tudo
			model.addAttribute("form", Map.ofEntries(Map.entry("nome", nome.trim()), Map.entry("email", email.trim()),
					Map.entry("cpf", cpf.trim()), Map.entry("dataNascimento", dataNascimento.trim()),
					Map.entry("telefone", telefone.trim())));
			return "perfil";
		}
		if (resultado.emailAlterado()) {
			// O login mudou: a sessão atual passa a usar o e-mail novo, sem pedir novo login
			atualizarSessao(contaService.buscarPorId(usuario.getId()), request, response);
		}
		redirect.addFlashAttribute("sucessoDados", resultado.emailAlterado()
				? "Atualizações salvas. Use o novo e-mail na próxima vez que entrar."
				: "Atualizações salvas com sucesso.");
		return "redirect:/perfil";
	}

	@PostMapping("/perfil/senha")
	public String alterarSenha(Principal principal, @RequestParam(defaultValue = "") String senhaAtual,
			@RequestParam(defaultValue = "") String novaSenha,
			@RequestParam(defaultValue = "") String confirmarNovaSenha, HttpServletRequest request,
			HttpServletResponse response, Model model, RedirectAttributes redirect) {

		Usuario usuario = usuarioLogado(principal);
		Map<String, String> erros = contaService.alterarSenha(usuario.getId(), senhaAtual, novaSenha, confirmarNovaSenha);
		if (!erros.isEmpty()) {
			carregarPerfil(principal, model);
			model.addAttribute("errosSenha", erros);
			return "perfil";
		}

		atualizarSessao(contaService.buscarPorId(usuario.getId()), request, response);
		redirect.addFlashAttribute("sucessoSenha", "Senha alterada com sucesso.");
		return "redirect:/perfil";
	}

	@PostMapping("/perfil/encerrar-conta")
	public String encerrarConta(Principal principal, @RequestParam(defaultValue = "") String senhaAtual,
			@RequestParam(defaultValue = "false") boolean confirmarEncerramento, HttpServletRequest request,
			HttpServletResponse response, Model model) {
		Usuario usuario = usuarioLogado(principal);
		Map<String, String> erros = new java.util.LinkedHashMap<>();
		if (!confirmarEncerramento) {
			erros.put("confirmacao", "Marque a confirmação para solicitar o encerramento da conta.");
		} else {
			erros.putAll(contaService.encerrarConta(usuario.getId(), senhaAtual));
		}
		if (!erros.isEmpty()) {
			carregarPerfil(principal, model);
			model.addAttribute("errosEncerramento", erros);
			model.addAttribute("abrirAreaPerigosa", true);
			return "perfil";
		}
		// Invalida o contexto e a sessão atuais imediatamente; ContaAtivaFilter protege sessões remanescentes.
		new SecurityContextLogoutHandler().logout(request, response, SecurityContextHolder.getContext().getAuthentication());
		return "redirect:/login?contaEncerrada=true";
	}
	// ---------------------------------------------------------------- apoio

	private Usuario usuarioLogado(Principal principal) {
		return contaService.buscarPorUsername(principal.getName())
				.orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado."));
	}

	private static final java.util.List<String> UFS = java.util.List.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES",
			"GO", "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

	// ---------------------------------------------------------------- meus endereços

	/** Adicionar (sem id) ou editar (com id) um endereço. Com erro, volta ao perfil com o formulário aberto. */
	@PostMapping("/perfil/enderecos")
	public String salvarEndereco(Principal principal, @RequestParam(required = false) Long id,
			@RequestParam(defaultValue = "") String tag, @RequestParam(defaultValue = "") String cep,
			@RequestParam(defaultValue = "") String endereco, @RequestParam(defaultValue = "") String numero,
			@RequestParam(defaultValue = "") String complemento, @RequestParam(defaultValue = "") String bairro,
			@RequestParam(defaultValue = "") String cidade, @RequestParam(defaultValue = "") String uf,
			@RequestParam(defaultValue = "false") boolean padrao, RedirectAttributes redirect) {
		Usuario usuario = usuarioLogado(principal);
		Map<String, String> erros = enderecoService.salvar(usuario.getId(), id,
				new EnderecoService.DadosEndereco(tag, cep, endereco, numero, complemento, bairro, cidade, uf), padrao);
		if (!erros.isEmpty()) {
			Map<String, String> form = new java.util.HashMap<>();
			form.put("id", id == null ? "" : String.valueOf(id));
			form.put("tag", tag);
			form.put("cep", cep);
			form.put("endereco", endereco);
			form.put("numero", numero);
			form.put("complemento", complemento);
			form.put("bairro", bairro);
			form.put("cidade", cidade);
			form.put("uf", uf);
			form.put("padrao", String.valueOf(padrao));
			redirect.addFlashAttribute("errosEndereco", erros);
			redirect.addFlashAttribute("formEndereco", form);
			return "redirect:/perfil#enderecos";
		}
		redirect.addFlashAttribute("sucessoEndereco", id == null ? "Endereço adicionado." : "Endereço atualizado.");
		return "redirect:/perfil#enderecos";
	}

	@PostMapping("/perfil/enderecos/{id}/padrao")
	public String enderecoPadrao(Principal principal, @PathVariable Long id, RedirectAttributes redirect) {
		boolean ok = enderecoService.definirPadrao(usuarioLogado(principal).getId(), id);
		redirect.addFlashAttribute(ok ? "sucessoEndereco" : "erroEndereco",
				ok ? "Endereço padrão alterado. O checkout passa a usar este endereço." : "Endereço não encontrado.");
		return "redirect:/perfil#enderecos";
	}

	@PostMapping("/perfil/enderecos/{id}/excluir")
	public String excluirEndereco(Principal principal, @PathVariable Long id, RedirectAttributes redirect) {
		boolean ok = enderecoService.excluir(usuarioLogado(principal).getId(), id);
		redirect.addFlashAttribute(ok ? "sucessoEndereco" : "erroEndereco", ok ? "Endereço excluído." : "Endereço não encontrado.");
		return "redirect:/perfil#enderecos";
	}

	private void carregarPerfil(Principal principal, Model model) {
		Usuario usuario = usuarioLogado(principal);
		var enderecos = enderecoService.listar(usuario.getId());
		model.addAttribute("usuario", usuario);
		model.addAttribute("ufs", UFS);
		model.addAttribute("enderecos", enderecos);
		// Incentivo ao cadastro completo (elegibilidade a promoções e campanhas)
		model.addAttribute("completude", com.example.nazomocambique.model.CompletudePerfil.de(usuario, enderecos.size()));
		model.addAttribute("tagsEndereco", EnderecoUsuario.TAGS);
		model.addAttribute("limiteEnderecos", EnderecoService.LIMITE);
		// Área perigosa: mostra antes do formulário o que impede ou se perde no encerramento
		model.addAttribute("pedidosEmAndamento", contaService.pedidosEmAndamento(usuario.getId()));
		model.addAttribute("pedidosNoPrazoTroca", contaService.pedidosNoPrazoDeTroca(usuario.getId()));
		model.addAttribute("saldoCarteira", carteiraService.saldo(usuario.getId()));
		if (!model.containsAttribute("errosEndereco")) {
			model.addAttribute("errosEndereco", Map.of());
		}
		if (!model.containsAttribute("errosEmail")) {
			model.addAttribute("errosEmail", Map.of());
		}
		if (!model.containsAttribute("errosDados")) {
			model.addAttribute("errosDados", Map.of());
		}
		if (!model.containsAttribute("errosEncerramento")) {
			model.addAttribute("errosEncerramento", Map.of());
		}
		if (!model.containsAttribute("errosSenha")) {
			model.addAttribute("errosSenha", Map.of());
		}
	}

	/** Troca o usuário guardado na sessão pelo registro atualizado, sem pedir novo login. */
	private void atualizarSessao(Usuario usuario, HttpServletRequest request, HttpServletResponse response) {
		AcessoUsuario atualizado = new AcessoUsuario(usuario);
		Authentication autenticacao = UsernamePasswordAuthenticationToken.authenticated(atualizado, null,
				atualizado.getAuthorities());
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(autenticacao);
		SecurityContextHolder.setContext(contexto);
		REPOSITORIO_SESSAO.saveContext(contexto, request, response);
	}
}
