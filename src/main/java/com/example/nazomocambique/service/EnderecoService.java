package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.EnderecoUsuario;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;
import com.example.nazomocambique.repository.UsuarioRepository;

/**
 * Endereços salvos do cliente. Regras:
 * <ul>
 *   <li>vários endereços por conta (até {@link #LIMITE});</li>
 *   <li>cada etiqueta (Casa, Trabalho) fica em no máximo um endereço: dar a etiqueta a outro endereço tira ela do
 *       anterior;</li>
 *   <li>exatamente um endereço é o padrão (o primeiro cadastrado já nasce padrão; excluir o padrão passa o posto para o
 *       mais antigo que sobrou);</li>
 *   <li>o padrão é copiado para os campos de endereço do {@link Usuario}, que o checkout usa para abrir preenchido.</li>
 * </ul>
 */
@Service
public class EnderecoService {

	public static final int LIMITE = 10;

	private static final Set<String> UFS = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT",
			"MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

	private final EnderecoUsuarioRepository enderecoRepository;
	private final UsuarioRepository usuarioRepository;

	public EnderecoService(EnderecoUsuarioRepository enderecoRepository, UsuarioRepository usuarioRepository) {
		this.enderecoRepository = enderecoRepository;
		this.usuarioRepository = usuarioRepository;
	}

	/** Dados do formulário de endereço. tag: "CASA", "TRABALHO" ou vazio. */
	public record DadosEndereco(String tag, String cep, String endereco, String numero, String complemento,
			String bairro, String cidade, String uf) {
	}

	/** Padrão primeiro. */
	@Transactional(readOnly = true)
	public List<EnderecoUsuario> listar(Long usuarioId) {
		return enderecoRepository.findByUsuarioIdOrderByPadraoDescIdAsc(usuarioId);
	}

	/**
	 * Cria (id nulo) ou altera um endereço da conta.
	 *
	 * @return erros por campo; vazio quando salvou
	 */
	@Transactional
	public Map<String, String> salvar(Long usuarioId, Long id, DadosEndereco d, boolean tornarPadrao) {
		Map<String, String> erros = new LinkedHashMap<>();
		EnderecoUsuario alvo;
		if (id != null) {
			alvo = enderecoRepository.findByIdAndUsuarioId(id, usuarioId).orElse(null);
			if (alvo == null) {
				erros.put("geral", "Endereço não encontrado.");
				return erros;
			}
		} else {
			if (enderecoRepository.countByUsuarioId(usuarioId) >= LIMITE) {
				erros.put("geral", "Você atingiu o limite de " + LIMITE + " endereços. Exclua um para adicionar outro.");
				return erros;
			}
			alvo = new EnderecoUsuario();
			alvo.setUsuarioId(usuarioId);
			alvo.setCriadoEm(LocalDateTime.now());
		}

		String tag = limpar(d.tag()).toUpperCase(Locale.ROOT);
		if (!tag.isEmpty() && !EnderecoUsuario.TAGS.containsKey(tag)) {
			erros.put("tag", "Escolha uma etiqueta válida.");
		}
		String cep = digitos(d.cep());
		if (cep.length() != 8) {
			erros.put("cep", "Informe um CEP com 8 números.");
		}
		String endereco = limpar(d.endereco());
		String numero = limpar(d.numero());
		String complemento = limpar(d.complemento());
		String bairro = limpar(d.bairro());
		String cidade = limpar(d.cidade());
		String uf = limpar(d.uf()).toUpperCase(Locale.ROOT);
		obrigatorio(erros, "endereco", endereco, 150, "Informe a rua ou avenida.");
		obrigatorio(erros, "numero", numero, 20, "Informe o número (ou s/n).");
		if (complemento.length() > 60) {
			erros.put("complemento", "O complemento pode ter até 60 caracteres.");
		}
		obrigatorio(erros, "bairro", bairro, 80, "Informe o bairro.");
		obrigatorio(erros, "cidade", cidade, 80, "Informe a cidade.");
		if (!UFS.contains(uf)) {
			erros.put("uf", "Escolha o estado.");
		}
		if (!erros.isEmpty()) {
			return erros;
		}
		if (jaExiste(usuarioId, cep, numero, complemento, alvo.getId())) {
			erros.put("geral", "Você já tem esse endereço salvo.");
			return erros;
		}

		// Etiqueta é única na conta: sai do endereço que a tinha
		if (!tag.isEmpty()) {
			for (EnderecoUsuario outro : enderecoRepository.findByUsuarioIdAndTag(usuarioId, tag)) {
				if (!outro.getId().equals(alvo.getId())) {
					outro.setTag(null);
					enderecoRepository.save(outro);
				}
			}
		}
		alvo.setTag(tag.isEmpty() ? null : tag);
		alvo.setCep(cep);
		alvo.setEndereco(endereco);
		alvo.setNumero(numero);
		alvo.setComplemento(complemento.isEmpty() ? null : complemento);
		alvo.setBairro(bairro);
		alvo.setCidade(cidade);
		alvo.setUf(uf);
		Optional<EnderecoUsuario> padraoAtual = enderecoRepository.findFirstByUsuarioIdAndPadraoTrue(usuarioId);
		boolean viraPadrao = tornarPadrao || padraoAtual.isEmpty() || alvo.isPadrao();
		enderecoRepository.save(alvo);
		if (viraPadrao) {
			marcarPadrao(usuarioId, alvo);
		}
		return erros;
	}

	/**
	 * "Salvar este endereço" no checkout, depois do pedido gravado. Não duplica: se a conta já tem um endereço com o
	 * mesmo CEP, número e complemento, não faz nada. Respeita o limite de endereços. Erros de validação são ignorados
	 * (o pedido já foi aceito com esses dados; salvar no perfil é só uma comodidade).
	 *
	 * @return true se um endereço novo foi salvo
	 */
	public boolean salvarDoCheckout(Long usuarioId, com.example.nazomocambique.model.DadosEntrega d) {
		if (usuarioId == null || d == null) return false;
		String cep = digitos(d.getCep());
		String numero = limpar(d.getNumero());
		String complemento = limpar(d.getComplemento());
		if (jaExiste(usuarioId, cep, numero, complemento, null)) return false;
		return salvar(usuarioId, null, new DadosEndereco(null, d.getCep(), d.getEndereco(), d.getNumero(), d.getComplemento(),
				d.getBairro(), d.getCidade(), d.getUf()), false).isEmpty();
	}

	/** Mesmo CEP, número e complemento (sem diferenciar maiúsculas) já salvos na conta, fora o endereço {@code ignorarId}. */
	private boolean jaExiste(Long usuarioId, String cep, String numero, String complemento, Long ignorarId) {
		return listar(usuarioId).stream().anyMatch(e -> !e.getId().equals(ignorarId) && cep.equals(digitos(e.getCep()))
				&& numero.equalsIgnoreCase(limpar(e.getNumero())) && complemento.equalsIgnoreCase(limpar(e.getComplemento())));
	}

	/** Botão "Definir como padrão". @return false se o endereço não é desta conta */
	@Transactional
	public boolean definirPadrao(Long usuarioId, Long id) {
		return enderecoRepository.findByIdAndUsuarioId(id, usuarioId).map(e -> {
			marcarPadrao(usuarioId, e);
			return true;
		}).orElse(false);
	}

	/** Exclui o endereço. Se era o padrão, o mais antigo que sobrou vira padrão. @return false se não é desta conta */
	@Transactional
	public boolean excluir(Long usuarioId, Long id) {
		Optional<EnderecoUsuario> alvo = enderecoRepository.findByIdAndUsuarioId(id, usuarioId);
		if (alvo.isEmpty()) {
			return false;
		}
		boolean eraPadrao = alvo.get().isPadrao();
		enderecoRepository.delete(alvo.get());
		enderecoRepository.flush();
		if (eraPadrao) {
			List<EnderecoUsuario> restantes = enderecoRepository.findByUsuarioIdOrderByPadraoDescIdAsc(usuarioId);
			if (restantes.isEmpty()) {
				espelhar(usuarioId, null);
			} else {
				marcarPadrao(usuarioId, restantes.get(0));
			}
		}
		return true;
	}

	/**
	 * O endereço dos campos do usuário foi alterado em outra tela (edição pelo admin na aba Usuários): leva a mudança
	 * para o endereço padrão, ou cria o primeiro endereço se a conta ainda não tem nenhum.
	 */
	@Transactional
	public void atualizarPadraoPeloUsuario(Usuario u) {
		boolean vazio = vazio(u.getCep()) && vazio(u.getEndereco()) && vazio(u.getNumero()) && vazio(u.getBairro())
				&& vazio(u.getCidade()) && vazio(u.getUf());
		Optional<EnderecoUsuario> padrao = enderecoRepository.findFirstByUsuarioIdAndPadraoTrue(u.getId());
		if (vazio) {
			// apagar tudo pela edição do perfil não exclui endereços: volta a mostrar o padrão
			padrao.ifPresent(e -> espelhar(u, e));
			return;
		}
		EnderecoUsuario e = padrao.orElseGet(() -> {
			EnderecoUsuario novo = new EnderecoUsuario();
			novo.setUsuarioId(u.getId());
			novo.setCriadoEm(LocalDateTime.now());
			novo.setPadrao(true);
			return novo;
		});
		e.setCep(u.getCep());
		e.setEndereco(u.getEndereco());
		e.setNumero(u.getNumero());
		e.setComplemento(u.getComplemento());
		e.setBairro(u.getBairro());
		e.setCidade(u.getCidade());
		e.setUf(u.getUf());
		enderecoRepository.save(e);
	}

	private void marcarPadrao(Long usuarioId, EnderecoUsuario escolhido) {
		for (EnderecoUsuario e : enderecoRepository.findByUsuarioIdOrderByPadraoDescIdAsc(usuarioId)) {
			boolean deveSer = e.getId().equals(escolhido.getId());
			if (e.isPadrao() != deveSer) {
				e.setPadrao(deveSer);
				enderecoRepository.save(e);
			}
		}
		escolhido.setPadrao(true);
		espelhar(usuarioId, escolhido);
	}

	private void espelhar(Long usuarioId, EnderecoUsuario e) {
		usuarioRepository.findById(usuarioId).ifPresent(u -> espelhar(u, e));
	}

	/** Copia o endereço padrão (ou nada, quando null) para os campos de endereço do usuário. */
	private void espelhar(Usuario u, EnderecoUsuario e) {
		u.setCep(e == null ? null : e.getCep());
		u.setEndereco(e == null ? null : e.getEndereco());
		u.setNumero(e == null ? null : e.getNumero());
		u.setComplemento(e == null ? null : e.getComplemento());
		u.setBairro(e == null ? null : e.getBairro());
		u.setCidade(e == null ? null : e.getCidade());
		u.setUf(e == null ? null : e.getUf());
		usuarioRepository.save(u);
	}

	private static void obrigatorio(Map<String, String> erros, String campo, String valor, int max, String mensagem) {
		if (valor.isEmpty()) {
			erros.put(campo, mensagem);
		} else if (valor.length() > max) {
			erros.put(campo, "Use até " + max + " caracteres.");
		}
	}

	private static boolean vazio(String s) {
		return s == null || s.isBlank();
	}

	private static String limpar(String valor) {
		return valor == null ? "" : valor.trim();
	}

	private static String digitos(String valor) {
		return valor == null ? "" : valor.replaceAll("\\D", "");
	}
}
