package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.RegistroAdmin;
import com.example.nazomocambique.repository.RegistroAdminRepository;

/**
 * Trilha das ações do painel administrativo. Cada POST em /admin/** vira uma linha (ver RegistroAdminInterceptor):
 * quem, quando, o que (nome amigável da ação) e um detalhe curto (ex.: nome do produto). Nunca grava senha, token,
 * chave Pix ou conteúdo de formulário além do detalhe escolhido aqui.
 */
@Service
public class RegistroAdminService {

	private static final Logger LOG = LoggerFactory.getLogger(RegistroAdminService.class);
	public static final int POR_PAGINA = 50;

	/** Prefixo do caminho -> nome da ação (o primeiro que casar vale; mais específicos primeiro). */
	private static final Map<String, String> ACOES = new LinkedHashMap<>();
	static {
		ACOES.put("/admin/produto/salvar", "Salvou produto");
		ACOES.put("/admin/produto/status/", "Ativou/desativou produto");
		ACOES.put("/admin/configuracoes/salvar", "Mudou cor principal ou logo");
		ACOES.put("/admin/configuracoes/restaurar", "Restaurou cor e logo");
		ACOES.put("/admin/configuracoes/personalizacao/salvar", "Mudou textos/cores do site");
		ACOES.put("/admin/configuracoes/personalizacao/restaurar", "Restaurou textos/cores do site");
		ACOES.put("/admin/configuracoes/cupons/chave", "Ligou/desligou cupons");
		ACOES.put("/admin/configuracoes/cupons/salvar", "Salvou cupom");
		ACOES.put("/admin/configuracoes/cupons/", "Ativou/desativou cupom");
		ACOES.put("/admin/configuracoes/frete/testar", "Testou o Melhor Envio");
		ACOES.put("/admin/configuracoes/frete/restaurar", "Restaurou o frete");
		ACOES.put("/admin/configuracoes/frete/", "Mudou o frete");
		ACOES.put("/admin/configuracoes/recursos/restaurar", "Restaurou recursos e acessibilidade");
		ACOES.put("/admin/configuracoes/recursos/", "Mudou recursos e acessibilidade");
		ACOES.put("/admin/configuracoes/campanhas/restaurar", "Restaurou as campanhas");
		ACOES.put("/admin/configuracoes/campanhas/salvar", "Salvou campanha");
		ACOES.put("/admin/configuracoes/campanhas/", "Publicou/excluiu campanha");
		ACOES.put("/admin/comercial/pix", "Mudou o Pix");
		ACOES.put("/admin/pix", "Mudou o Pix");
		ACOES.put("/admin/comercial/cashback", "Mudou o cashback");
		ACOES.put("/admin/cashback", "Mudou o cashback");
		ACOES.put("/admin/comercial/emails", "Mudou os e-mails de pedido");
		ACOES.put("/admin/avaliacoes/", "Moderou avaliação");
		ACOES.put("/admin/usuarios", "Alterou usuário");
		ACOES.put("/admin/usuario", "Alterou usuário");
		ACOES.put("/admin/pedidos/", "Alterou pedido");
		ACOES.put("/admin/separacao", "Separação de pedido");
	}

	private final RegistroAdminRepository repositorio;

	public RegistroAdminService(RegistroAdminRepository repositorio) {
		this.repositorio = repositorio;
	}

	static String acao(String caminho) {
		for (Map.Entry<String, String> e : ACOES.entrySet()) {
			if (caminho.startsWith(e.getKey())) {
				return e.getValue();
			}
		}
		return "Ação no painel";
	}

	/** Grava em transação própria: se falhar, só vai para o log (nunca desfaz o que o admin fez). */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void registrar(String usuario, String caminho, String detalhe, boolean sucesso) {
		try {
			RegistroAdmin r = new RegistroAdmin();
			r.setQuando(LocalDateTime.now());
			r.setUsuario(cortar(usuario == null || usuario.isBlank() ? "desconhecido" : usuario, 150));
			r.setCaminho(cortar(caminho, 200));
			r.setAcao(acao(caminho));
			r.setDetalhe(detalhe == null || detalhe.isBlank() ? null : cortar(detalhe.replaceAll("\\p{Cntrl}", " ").strip(), 300));
			r.setSucesso(sucesso);
			repositorio.save(r);
		} catch (RuntimeException e) {
			LOG.warn("Não foi possível registrar ação do painel: {}", e.getClass().getSimpleName());
		}
	}

	public Page<RegistroAdmin> buscar(String termo, int pagina) {
		String t = termo == null || termo.isBlank() ? null : termo.trim();
		return repositorio.buscar(t, PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
	}

	private static String cortar(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}
}
