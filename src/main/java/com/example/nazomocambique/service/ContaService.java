package com.example.nazomocambique.service;

import com.example.nazomocambique.model.StatusPedido;

import com.example.nazomocambique.model.Pedido;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.securityconfig.AcessoUsuario;

/**
 * Regras da conta do usuário: entrar (login), criar conta, alterar e-mail, senha e dados pessoais.
 * Também é o UserDetailsService do Spring Security: o login do formulário e a sessão usam {@link #loadUserByUsername}.
 * O e-mail é guardado no campo "username" (é o que o formulário de login usa), sempre em minúsculas.
 * Os métodos de gravação devolvem um mapa campo -> mensagem; mapa vazio significa que deu certo.
 */
@Service
public class ContaService implements UserDetailsService {

	private static final Pattern FORMATO_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
	private static final int EMAIL_MAX = 150;
	private static final int NOME_MIN = 2;
	private static final int NOME_MAX = 80;
	// BCrypt só considera os primeiros 72 bytes; o limite de 64 caracteres deixa folga para acentos
	private static final int SENHA_MIN = 8;
	private static final int SENHA_MAX = 64;

	private static final String MSG_EMAIL_EM_USO = "Este e-mail já está cadastrado. Tente entrar ou use outro e-mail.";
	private static final String MSG_SENHA_REGRA = "A senha deve ter de 8 a 64 caracteres, com pelo menos uma letra e um número.";

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final EnderecoService enderecoService;
	private final AnonimizacaoContaService anonimizacaoContaService;
	private final com.example.nazomocambique.repository.PedidoRepository pedidoRepository;

	public ContaService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
			EnderecoService enderecoService, AnonimizacaoContaService anonimizacaoContaService,
			com.example.nazomocambique.repository.PedidoRepository pedidoRepository) {
		this.pedidoRepository = pedidoRepository;
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.enderecoService = enderecoService;
		this.anonimizacaoContaService = anonimizacaoContaService;
	}


	// ---------------------------------------------------------------- login

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		// E-mails são gravados em minúsculas: quem digita "Maria@Email.com" no login também entra
		Usuario usuario = usuarioRepository.findByUsername(username)
				.or(() -> usuarioRepository.findByUsername(username == null ? "" : username.trim().toLowerCase(Locale.ROOT)))
				.orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + username));
		return new AcessoUsuario(usuario);
	}

	// ---------------------------------------------------------------- consulta

	public Optional<Usuario> buscarPorUsername(String username) {
		return usuarioRepository.findByUsername(username);
	}

	public List<Usuario> listar() {
		return usuarioRepository.findAll();
	}

	/**
	 * Grava o usuário: sem perfil vira ROLE_USUARIO; a senha recebida em texto é criptografada e, ao editar
	 * um usuário existente com senha em branco, a senha atual é mantida.
	 */
	public Long salvar(Usuario usuario) {
		if (usuario.getRole() == null || usuario.getRole().trim().isEmpty()) {
			usuario.setRole("ROLE_USUARIO");
		}
		if (usuario.getId() != null) {
			Usuario usuarioBanco = buscarPorId(usuario.getId());
			if (usuario.getSenha() == null || usuario.getSenha().trim().isEmpty()) {
				usuario.setSenha(usuarioBanco.getSenha());
			} else {
				usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
			}
		} else if (usuario.getSenha() != null && !usuario.getSenha().trim().isEmpty()) {
			usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
		}
		return usuarioRepository.save(usuario).getId();
	}

	public Optional<Usuario> buscarPorIdOpcional(Long id) {
		return id == null ? Optional.empty() : usuarioRepository.findById(id);
	}

	public Usuario buscarPorId(Long id) {
		return usuarioRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado: " + id));
	}

	public static String normalizarEmail(String email) {
		return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
	}

	// ---------------------------------------------------------------- criar conta

	/** Cadastro já com o aceite dos termos (uso interno e testes). */
	public Map<String, String> cadastrar(String nome, String email, String senha, String confirmacao) {
		return cadastrar(nome, email, senha, confirmacao, true);
	}

	/**
	 * Cadastro pela tela: sem marcar "Li e aceito os Termos e a Política de Privacidade" a conta não é criada.
	 * A data do aceite fica gravada na conta.
	 */
	public Map<String, String> cadastrar(String nome, String email, String senha, String confirmacao, boolean aceitouTermos) {
		Map<String, String> erros = new LinkedHashMap<>();

		String nomeLimpo = nome == null ? "" : nome.trim();
		if (nomeLimpo.isEmpty()) {
			erros.put("nome", "Informe seu nome.");
		} else if (nomeLimpo.length() < NOME_MIN || nomeLimpo.length() > NOME_MAX) {
			erros.put("nome", "O nome deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
		}

		String emailLimpo = normalizarEmail(email);
		String erroEmail = validarEmail(emailLimpo);
		if (erroEmail != null) {
			erros.put("email", erroEmail);
		} else if (usuarioRepository.existsByUsernameIgnoreCase(emailLimpo)) {
			erros.put("email", MSG_EMAIL_EM_USO);
		}

		validarNovaSenha(senha, confirmacao, "senha", "confirmarSenha", erros);
		if (!aceitouTermos) {
			erros.put("termos", "Para criar a conta, aceite os Termos e Condições e a Política de Privacidade.");
		}

		if (!erros.isEmpty()) {
			return erros;
		}

		Usuario usuario = new Usuario();
		usuario.setTermosAceitosEm(java.time.LocalDateTime.now());
		usuario.setNome(nomeLimpo);
		usuario.setUsername(emailLimpo);
		usuario.setEmail(emailLimpo);
		usuario.setSenha(senha); // salvar() criptografa
		usuario.setRole("ROLE_USUARIO");
		usuario.setAtivo(true);
		try {
			salvar(usuario);
		} catch (DataIntegrityViolationException e) {
			// duas pessoas cadastrando o mesmo e-mail ao mesmo tempo (a coluna é única)
			erros.put("email", MSG_EMAIL_EM_USO);
		}
		return erros;
	}

	// ---------------------------------------------------------------- perfil

	public Map<String, String> alterarEmail(Long usuarioId, String senhaAtual, String novoEmail) {
		Map<String, String> erros = new LinkedHashMap<>();
		Usuario usuario = buscarPorId(usuarioId);

		if (!senhaConfere(senhaAtual, usuario)) {
			erros.put("senhaAtual", "Senha atual incorreta.");
		}

		String emailLimpo = normalizarEmail(novoEmail);
		String erroEmail = validarEmail(emailLimpo);
		if (erroEmail != null) {
			erros.put("novoEmail", erroEmail);
		} else if (emailLimpo.equalsIgnoreCase(usuario.getUsername())) {
			erros.put("novoEmail", "Este já é o e-mail da sua conta.");
		} else if (usuarioRepository.existsByUsernameIgnoreCaseAndIdNot(emailLimpo, usuario.getId())) {
			erros.put("novoEmail", MSG_EMAIL_EM_USO);
		}

		if (!erros.isEmpty()) {
			return erros;
		}

		usuario.setUsername(emailLimpo);
		usuario.setEmail(emailLimpo);
		try {
			usuarioRepository.save(usuario);
		} catch (DataIntegrityViolationException e) {
			erros.put("novoEmail", MSG_EMAIL_EM_USO);
		}
		return erros;
	}

	public Map<String, String> alterarSenha(Long usuarioId, String senhaAtual, String novaSenha, String confirmacao) {
		Map<String, String> erros = new LinkedHashMap<>();
		Usuario usuario = buscarPorId(usuarioId);

		boolean atualOk = senhaConfere(senhaAtual, usuario);
		if (!atualOk) {
			erros.put("senhaAtual", "Senha atual incorreta.");
		}

		validarNovaSenha(novaSenha, confirmacao, "novaSenha", "confirmarNovaSenha", erros);

		if (atualOk && !erros.containsKey("novaSenha") && novaSenha.equals(senhaAtual)) {
			erros.put("novaSenha", "A nova senha deve ser diferente da senha atual.");
		}

		if (!erros.isEmpty()) {
			return erros;
		}

		usuario.setSenha(passwordEncoder.encode(novaSenha));
		usuarioRepository.save(usuario);
		return erros;
	}

	/**
	 * Encerra voluntariamente uma conta de cliente. Mantém os registros comerciais vinculados
	 * para cumprimento de obrigações legais e exercício regular de direitos; a retenção deve
	 * observar a política de privacidade e os prazos aplicáveis.
	 */
	/**
	 * Códigos dos pedidos ainda não entregues nem cancelados. Com algum deles a conta não pode ser encerrada:
	 * os avisos (envio, rastreio, entrega, estorno) vão para o e-mail da conta, que a anonimização apaga,
	 * e o cliente perderia o acesso ao rastreio e ao pedido de troca ou desistência.
	 */
	public List<String> pedidosEmAndamento(Long usuarioId) {
		java.util.Set<String> codigos = new java.util.LinkedHashSet<>();
		pedidoRepository.findByUsuarioIdAndStatusNotInOrderByIdAsc(usuarioId, List.of(StatusPedido.ENTREGUE, StatusPedido.CANCELADO))
				.forEach(p -> codigos.add(p.getCodigo()));
		// troca ou devolução aberta: a resposta da equipe e as instruções de postagem vão para o e-mail da conta
		codigos.addAll(pedidoRepository.codigosComDevolucaoEmAndamento(usuarioId,
				List.of(com.example.nazomocambique.model.SolicitacaoDevolucao.ABERTA, com.example.nazomocambique.model.SolicitacaoDevolucao.APROVADA)));
		return List.copyOf(codigos);
	}

	/**
	 * Pedidos entregues que ainda estão no prazo de troca, desistência ou defeito. Não impedem o encerramento (seria
	 * prender a conta por até 90 dias), mas a tela avisa que, depois de encerrar, o pedido só pode ser feito por e-mail.
	 */
	@Transactional(readOnly = true)
	public List<String> pedidosNoPrazoDeTroca(Long usuarioId) {
		LocalDateTime agora = LocalDateTime.now();
		return pedidoRepository.findByUsuarioIdAndStatusOrderByIdAsc(usuarioId, StatusPedido.ENTREGUE).stream()
				.filter(p -> !DevolucaoService.opcoesNoPrazo(DevolucaoService.entregueEm(p), agora).isEmpty())
				.map(Pedido::getCodigo).toList();
	}

	@Transactional
	public Map<String, String> encerrarConta(Long usuarioId, String senhaAtual) {
		Map<String, String> erros = new LinkedHashMap<>();
		Usuario usuario = buscarPorId(usuarioId);
		if (!"ROLE_USUARIO".equals(usuario.getRole())) {
			erros.put("geral", "Este recurso está disponível somente para contas de clientes.");
			return erros;
		}
		if (!usuario.getAtivo()) {
			erros.put("geral", "Esta conta já está encerrada ou desativada.");
			return erros;
		}
		List<String> emAndamento = pedidosEmAndamento(usuarioId);
		if (!emAndamento.isEmpty()) {
			erros.put("pedidos", "Você tem " + (emAndamento.size() == 1 ? "um pedido" : emAndamento.size() + " pedidos")
					+ " em andamento ou com troca aberta (" + String.join(", ", emAndamento) + "). Para não perder os avisos de envio, o rastreio"
					+ " e as respostas da troca, a conta só pode ser encerrada depois que " + (emAndamento.size() == 1 ? "ele for concluído." : "eles forem concluídos."));
			return erros;
		}
		if (!senhaConfere(senhaAtual, usuario)) {
			erros.put("senhaAtual", "Senha atual incorreta. Confirme sua identidade para continuar.");
			return erros;
		}
		usuario.setAtivo(false);
		usuario.setDataInativacao(LocalDateTime.now());
		usuario.setEncerramentoSolicitadoPeloUsuario(true);
		// mesma transação: se qualquer exclusão falhar, a conta continua ativa e intacta
		anonimizacaoContaService.anonimizarDadosDispensaveis(usuario);
		usuario.setDadosAnonimizadosEm(LocalDateTime.now());
		usuarioRepository.save(usuario);
		return erros;
	}
	/** Tudo o que a tela "Meu perfil" envia de uma vez. O CPF só é aceito enquanto a conta ainda não tem um. */
	public record DadosPerfil(String nome, String email, String senhaAtual, String cpf, String dataNascimento,
			String telefone, String cep, String endereco, String numero, String complemento, String bairro, String cidade,
			String uf) {
	}

	/** Resultado de {@link #atualizarPerfil}: erros por campo (vazio = salvou) e se o e-mail de acesso mudou. */
	public record ResultadoPerfil(Map<String, String> erros, boolean emailAlterado) {
	}

	private static final java.util.Set<String> UFS = java.util.Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES",
			"GO", "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

	/**
	 * Salva o perfil (visualizar + editar numa tela só): nome, e-mail, telefone, CPF e data de nascimento. Os endereços do
	 * cliente ficam em {@link EnderecoService}; aqui o endereço só é salvo quando vem preenchido (edição pelo admin). O CPF, depois de informado, não muda mais. Trocar o e-mail (que é o login) exige a senha atual. Telefone e
	 * CEP são guardados só com números. Nada é gravado se algum campo tiver erro.
	 */
	public ResultadoPerfil atualizarPerfil(Long usuarioId, DadosPerfil d) {
		return salvarPerfil(usuarioId, d, false);
	}

	/**
	 * Mesmos dados do perfil, editados pelo administrador na aba Usuários. Diferenças em relação ao próprio usuário:
	 * trocar o e-mail não pede senha (o admin não sabe a senha da pessoa) e o CPF pode ser corrigido mesmo já
	 * informado (deixar o campo vazio mantém o CPF atual).
	 */
	public ResultadoPerfil atualizarPerfilPeloAdmin(Long usuarioId, DadosPerfil d) {
		return salvarPerfil(usuarioId, d, true);
	}

	private ResultadoPerfil salvarPerfil(Long usuarioId, DadosPerfil d, boolean peloAdmin) {
		Map<String, String> erros = new LinkedHashMap<>();
		Usuario usuario = buscarPorId(usuarioId);

		String nome = limpar(d.nome());
		if (nome.isEmpty()) {
			erros.put("nome", "Informe seu nome.");
		} else if (nome.length() < NOME_MIN || nome.length() > NOME_MAX) {
			erros.put("nome", "O nome deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
		}

		String email = normalizarEmail(d.email());
		boolean emailAlterado = !email.equalsIgnoreCase(normalizarEmail(usuario.getUsername()));
		// Só valida o formato quando o e-mail muda: contas antigas/de teste (ex.: "admin") podem salvar o resto do perfil
		String erroEmail = emailAlterado ? validarEmail(email) : null;
		if (erroEmail != null) {
			erros.put("email", erroEmail);
		} else if (emailAlterado) {
			if (usuarioRepository.existsByUsernameIgnoreCaseAndIdNot(email, usuario.getId())) {
				erros.put("email", MSG_EMAIL_EM_USO);
			}
			if (!peloAdmin && !senhaConfere(d.senhaAtual(), usuario)) {
				erros.put("senhaAtual", "Para trocar o e-mail, informe sua senha atual corretamente.");
			}
		}

		// CPF: já informado = imutável (o que vier da tela é ignorado); ainda vazio = pode ser informado agora
		String cpfNovo = null;
		// (o administrador pode corrigir um CPF já informado; vazio mantém o atual)
		if (peloAdmin || usuario.getCpf() == null || usuario.getCpf().isBlank()) {
			String cpfLimpo = digitos(d.cpf());
			if (!cpfLimpo.isEmpty() && !cpfLimpo.equals(usuario.getCpf())) {
				if (!cpfValido(cpfLimpo)) {
					erros.put("cpf", "CPF inválido. Confira os números digitados.");
				} else if (usuarioRepository.existsByCpfAndIdNot(cpfLimpo, usuario.getId())) {
					erros.put("cpf", "Este CPF já está cadastrado em outra conta.");
				} else {
					cpfNovo = cpfLimpo;
				}
			}
		}

		LocalDate nascimento = null;
		if (d.dataNascimento() != null && !d.dataNascimento().isBlank()) {
			try {
				nascimento = LocalDate.parse(d.dataNascimento().trim()); // formato do campo date: aaaa-mm-dd
				if (nascimento.isAfter(LocalDate.now()) || nascimento.getYear() < 1900) {
					erros.put("dataNascimento", "Informe uma data de nascimento válida.");
				}
			} catch (DateTimeParseException e) {
				erros.put("dataNascimento", "Informe uma data de nascimento válida.");
			}
		}

		String telefone = digitos(d.telefone());
		if (!telefone.isEmpty() && (telefone.length() < 10 || telefone.length() > 11)) {
			erros.put("telefone", "Informe um telefone com DDD, ex.: (51) 99999-9999.");
		}
		String cep = digitos(d.cep());
		if (!cep.isEmpty() && cep.length() != 8) {
			erros.put("cep", "O CEP deve ter 8 números.");
		}
		String endereco = limpar(d.endereco());
		String numero = limpar(d.numero());
		String complemento = limpar(d.complemento());
		String bairro = limpar(d.bairro());
		String cidade = limpar(d.cidade());
		String uf = limpar(d.uf()).toUpperCase(Locale.ROOT);
		if (endereco.length() > 150) erros.put("endereco", "A rua pode ter até 150 caracteres.");
		if (numero.length() > 20) erros.put("numero", "O número pode ter até 20 caracteres.");
		if (complemento.length() > 60) erros.put("complemento", "O complemento pode ter até 60 caracteres.");
		if (bairro.length() > 80) erros.put("bairro", "O bairro pode ter até 80 caracteres.");
		if (cidade.length() > 80) erros.put("cidade", "A cidade pode ter até 80 caracteres.");
		if (!uf.isEmpty() && !UFS.contains(uf)) erros.put("uf", "Escolha um estado válido.");

		if (!erros.isEmpty()) {
			return new ResultadoPerfil(erros, false);
		}

		usuario.setNome(nome);
		if (emailAlterado) {
			usuario.setUsername(email);
			usuario.setEmail(email);
		} else if (usuario.getEmail() == null || usuario.getEmail().isBlank()) {
			usuario.setEmail(email);
		}
		if (cpfNovo != null) {
			usuario.setCpf(cpfNovo);
		}
		usuario.setDataNascimento(nascimento);
		usuario.setTelefone(telefone.isEmpty() ? null : telefone);
		// Endereço só vem da edição pelo admin; a tela de perfil do cliente agora tem a seção "Meus endereços"
		boolean comEndereco = d.endereco() != null;
		if (comEndereco) {
			usuario.setCep(cep.isEmpty() ? null : cep);
			usuario.setEndereco(endereco.isEmpty() ? null : endereco);
			usuario.setNumero(numero.isEmpty() ? null : numero);
			usuario.setComplemento(complemento.isEmpty() ? null : complemento);
			usuario.setBairro(bairro.isEmpty() ? null : bairro);
			usuario.setCidade(cidade.isEmpty() ? null : cidade);
			usuario.setUf(uf.isEmpty() ? null : uf);
		}
		try {
			usuarioRepository.save(usuario);
		} catch (DataIntegrityViolationException e) {
			// duas contas disputando o mesmo e-mail ou CPF ao mesmo tempo (as colunas são únicas)
			erros.put(emailAlterado ? "email" : "cpf", emailAlterado ? MSG_EMAIL_EM_USO : "Este CPF já está cadastrado em outra conta.");
			return new ResultadoPerfil(erros, false);
		}
		if (comEndereco) {
			enderecoService.atualizarPadraoPeloUsuario(usuario);
		}
		return new ResultadoPerfil(erros, emailAlterado);
	}

	private static String limpar(String valor) {
		return valor == null ? "" : valor.trim();
	}

	private static String digitos(String valor) {
		return valor == null ? "" : valor.replaceAll("\\D", "");
	}

	// ---------------------------------------------------------------- validações

	/** CPF com 11 dígitos, sem sequência repetida e com os dois dígitos verificadores corretos. */
	private boolean cpfValido(String cpf) {
		if (cpf.length() != 11 || cpf.chars().distinct().count() == 1) {
			return false;
		}
		return digitoVerificador(cpf, 9) == cpf.charAt(9) - '0' && digitoVerificador(cpf, 10) == cpf.charAt(10) - '0';
	}

	private int digitoVerificador(String cpf, int quantidade) {
		int soma = 0;
		for (int i = 0; i < quantidade; i++) {
			soma += (cpf.charAt(i) - '0') * (quantidade + 1 - i);
		}
		int resto = (soma * 10) % 11;
		return resto == 10 ? 0 : resto;
	}

	/** @return mensagem de erro, ou null quando o e-mail (já normalizado) é válido */
	private String validarEmail(String email) {
		if (email.isEmpty()) {
			return "Informe o e-mail.";
		}
		if (email.length() > EMAIL_MAX || !FORMATO_EMAIL.matcher(email).matches()) {
			return "Informe um e-mail válido, como nome@exemplo.com.";
		}
		return null;
	}

	private void validarNovaSenha(String senha, String confirmacao, String campoSenha, String campoConfirmacao,
			Map<String, String> erros) {
		if (senha == null || senha.isEmpty()) {
			erros.put(campoSenha, "Informe a senha.");
		} else if (!senhaForte(senha)) {
			erros.put(campoSenha, MSG_SENHA_REGRA);
		}

		if (confirmacao == null || confirmacao.isEmpty()) {
			erros.put(campoConfirmacao, "Repita a senha para confirmar.");
		} else if (!erros.containsKey(campoSenha) && !confirmacao.equals(senha)) {
			erros.put(campoConfirmacao, "As senhas não coincidem.");
		}
	}

	private boolean senhaForte(String senha) {
		if (senha.length() < SENHA_MIN || senha.length() > SENHA_MAX) {
			return false;
		}
		boolean temLetra = senha.chars().anyMatch(Character::isLetter);
		boolean temNumero = senha.chars().anyMatch(Character::isDigit);
		return temLetra && temNumero;
	}

	private boolean senhaConfere(String senhaDigitada, Usuario usuario) {
		return senhaDigitada != null && !senhaDigitada.isEmpty() && usuario.getSenha() != null
				&& passwordEncoder.matches(senhaDigitada, usuario.getSenha());
	}
}
