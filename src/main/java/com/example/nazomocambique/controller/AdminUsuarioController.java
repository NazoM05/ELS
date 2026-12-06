package com.example.nazomocambique.controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.securityconfig.AcessoUsuario;
import com.example.nazomocambique.service.ContaService;
import com.example.nazomocambique.service.ContaService.DadosPerfil;
import com.example.nazomocambique.service.ContaService.ResultadoPerfil;
import com.example.nazomocambique.service.GestaoUsuarioService;
import com.example.nazomocambique.service.GestaoUsuarioService.GestaoUsuarioException;
import com.example.nazomocambique.service.GestaoUsuarioService.ResumoUsuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Aba "Usuários" do administrador: lista, ficha com histórico de pedidos, ativar/desativar conta e editar os dados
 * do perfil (duplo clique na linha da lista abre o formulário).
 * Só ADMIN (regra de /admin/** no SecurityConfig, repetida aqui). O POST de status exige token CSRF.
 */
@Controller
@RequestMapping("/admin/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUsuarioController {

	private static final SecurityContextRepository REPOSITORIO_SESSAO = new HttpSessionSecurityContextRepository();
	private static final List<String> UFS = List.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT",
			"MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

	private final GestaoUsuarioService gestaoUsuarioService;
	private final ContaService contaService;

	public AdminUsuarioController(GestaoUsuarioService gestaoUsuarioService, ContaService contaService) {
		this.gestaoUsuarioService = gestaoUsuarioService;
		this.contaService = contaService;
	}

	@GetMapping
	public String listar(Model model, Principal principal) {
		List<ResumoUsuario> usuarios = gestaoUsuarioService.listar(principal.getName());
		long ativos = usuarios.stream().filter(r -> r.getUsuario().getAtivo()).count();
		model.addAttribute("usuarios", usuarios);
		model.addAttribute("perfis", GestaoUsuarioService.PERFIS);
		model.addAttribute("totalAtivos", ativos);
		model.addAttribute("totalInativos", usuarios.size() - ativos);
		model.addAttribute("ufs", UFS);
		return "admin/usuario/listar";
	}

	@GetMapping("/{id}")
	public String detalhes(@PathVariable Long id, Model model, Principal principal) {
		model.addAttribute("detalhe", gestaoUsuarioService.detalhar(id, principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado.")));
		model.addAttribute("statusPedido", StatusPedido.values());
		model.addAttribute("perfis", GestaoUsuarioService.PERFIS);
		return "admin/usuario/detalhes";
	}

	/**
	 * Salva os dados do perfil da conta (formulário aberto com duplo clique na lista). Com erro, volta para a lista com
	 * o formulário reaberto, o que foi digitado e a mensagem de cada campo.
	 */
	@PostMapping("/{id}/dados")
	public String salvarDados(@PathVariable Long id,
			@RequestParam(defaultValue = "") String nome,
			@RequestParam(defaultValue = "") String email,
			@RequestParam(defaultValue = "") String telefone,
			@RequestParam(defaultValue = "") String cpf,
			@RequestParam(defaultValue = "") String cep,
			@RequestParam(defaultValue = "") String dataNascimento,
			@RequestParam(defaultValue = "") String endereco,
			@RequestParam(defaultValue = "") String numero,
			@RequestParam(defaultValue = "") String complemento,
			@RequestParam(defaultValue = "") String bairro,
			@RequestParam(defaultValue = "") String cidade,
			@RequestParam(defaultValue = "") String uf,
			Principal principal, HttpServletRequest request, HttpServletResponse response,
			RedirectAttributes redirect) {
		Usuario alvo = contaService.buscarPorIdOpcional(id).orElse(null);
		if (alvo == null) {
			redirect.addFlashAttribute("erro", "Usuário não encontrado.");
			return "redirect:/admin/usuarios";
		}
		boolean propriaConta = alvo.getUsername() != null && alvo.getUsername().equalsIgnoreCase(principal.getName());

		DadosPerfil dados = new DadosPerfil(nome, email, null, cpf, dataNascimento, telefone, cep, endereco, numero,
				complemento, bairro, cidade, uf);
		ResultadoPerfil resultado = contaService.atualizarPerfilPeloAdmin(id, dados);
		if (!resultado.erros().isEmpty()) {
			Map<String, String> form = new LinkedHashMap<>();
			form.put("nome", nome);
			form.put("email", email);
			form.put("telefone", telefone);
			form.put("cpf", cpf);
			form.put("cep", cep);
			form.put("dataNascimento", dataNascimento);
			form.put("endereco", endereco);
			form.put("numero", numero);
			form.put("complemento", complemento);
			form.put("bairro", bairro);
			form.put("cidade", cidade);
			form.put("uf", uf);
			redirect.addFlashAttribute("editarId", id);
			redirect.addFlashAttribute("editarForm", form);
			redirect.addFlashAttribute("editarErros", resultado.erros());
			redirect.addFlashAttribute("erro", "Não foi possível salvar. Confira os campos destacados.");
			return "redirect:/admin/usuarios";
		}

		Usuario atualizado = contaService.buscarPorId(id);
		if (propriaConta && resultado.emailAlterado()) {
			// o admin trocou o próprio e-mail (que é o login): atualiza a sessão para não ser desconectado
			AcessoUsuario acesso = new AcessoUsuario(atualizado);
			Authentication autenticacao = UsernamePasswordAuthenticationToken.authenticated(acesso, null,
					acesso.getAuthorities());
			SecurityContext contexto = SecurityContextHolder.createEmptyContext();
			contexto.setAuthentication(autenticacao);
			SecurityContextHolder.setContext(contexto);
			REPOSITORIO_SESSAO.saveContext(contexto, request, response);
		}
		redirect.addFlashAttribute("mensagemOk", "Dados de " + atualizado.getNomeExibicao() + " atualizados."
				+ (resultado.emailAlterado() && !propriaConta ? " A pessoa passa a entrar com o novo e-mail." : ""));
		return "redirect:/admin/usuarios";
	}

	/** Troca o perfil da conta (Cliente, Separador ou Administrador). "retorno" funciona como no status. */
	@PostMapping("/{id}/perfil")
	public String alterarPerfil(@PathVariable Long id, @RequestParam String perfil,
			@RequestParam(defaultValue = "lista") String retorno, Principal principal, RedirectAttributes redirect) {
		String destino = "detalhe".equals(retorno) ? "redirect:/admin/usuarios/" + id : "redirect:/admin/usuarios";
		try {
			boolean mudou = gestaoUsuarioService.alterarPerfil(id, perfil, principal.getName());
			redirect.addFlashAttribute("mensagemOk", mudou
					? "Perfil alterado para " + GestaoUsuarioService.PERFIS.get(perfil) + "."
					: "A conta já tinha esse perfil.");
		} catch (GestaoUsuarioException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		return destino;
	}

	/** Botões Ativar/Desativar. "retorno" diz para onde voltar: a lista (padrão) ou a ficha do usuário. */
	@PostMapping("/{id}/status")
	public String alterarStatus(@PathVariable Long id, @RequestParam boolean ativo,
			@RequestParam(defaultValue = "lista") String retorno, Principal principal, RedirectAttributes redirect) {
		String destino = "detalhe".equals(retorno) ? "redirect:/admin/usuarios/" + id : "redirect:/admin/usuarios";
		try {
			boolean mudou = gestaoUsuarioService.alterarAtivo(id, ativo, principal.getName());
			if (mudou) {
				redirect.addFlashAttribute("mensagemOk", ativo ? "Conta ativada." : "Conta desativada.");
			} else {
				redirect.addFlashAttribute("mensagemOk", ativo ? "A conta já estava ativa." : "A conta já estava desativada.");
			}
		} catch (GestaoUsuarioException e) {
			redirect.addFlashAttribute("erro", e.getMessage());
		}
		return destino;
	}
}
