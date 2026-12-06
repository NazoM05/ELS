package com.example.nazomocambique.service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import com.example.nazomocambique.model.AvisoEstoque;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.ProdutoRepository;

/**
 * "Avise-me quando chegar": guarda o e-mail para um tamanho esgotado e, quando o admin repõe o estoque desse tamanho,
 * manda um e-mail e apaga o pedido de aviso. Sem SMTP configurado o aviso fica guardado e sai na próxima reposição.
 */
@Service
public class AvisoEstoqueService {

	private static final Logger LOG = LoggerFactory.getLogger(AvisoEstoqueService.class);
	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]{2,}$");
	/** Limite de avisos pendentes por e-mail (evita usar o formulário para encher a caixa de alguém). */
	static final int MAX_POR_EMAIL = 10;

	private final AvisoEstoqueRepository repositorio;
	private final ProdutoRepository produtoRepository;
	private final EnvioEmail envioEmail;
	private final String urlBase;

	public AvisoEstoqueService(AvisoEstoqueRepository repositorio, ProdutoRepository produtoRepository,
			EnvioEmail envioEmail, @Value("${app.url-publica:${RENDER_EXTERNAL_URL:}}") String urlBase) {
		this.repositorio = repositorio;
		this.produtoRepository = produtoRepository;
		this.envioEmail = envioEmail;
		this.urlBase = urlBase == null ? "" : urlBase.replaceAll("/+$", "");
	}

	/**
	 * Registra o aviso. Devolve a mensagem para mostrar ao cliente.
	 * @throws IllegalArgumentException com a mensagem do erro (e-mail inválido, tamanho que não está esgotado...)
	 */
	@Transactional
	public String registrar(Long produtoId, String tamanho, String emailDigitado) {
		String email = emailDigitado == null ? "" : emailDigitado.trim().toLowerCase(Locale.ROOT);
		if (email.length() > 150 || !EMAIL.matcher(email).matches()) {
			throw new IllegalArgumentException("Digite um e-mail válido para receber o aviso.");
		}
		Produto produto = produtoRepository.findById(produtoId).filter(Produto::isStatus)
				.orElseThrow(() -> new IllegalArgumentException("Produto não encontrado."));
		String t = tamanho == null ? "" : tamanho.trim();
		if (!produto.getTamanhosDisponiveis().contains(t)) {
			throw new IllegalArgumentException("Escolha um dos tamanhos esgotados.");
		}
		Integer q = produto.getEstoque() == null ? null : produto.getEstoque().get(t);
		if (q != null && q > 0) {
			throw new IllegalArgumentException("O tamanho " + t + " está disponível: já dá para comprar.");
		}
		if (repositorio.existsByProdutoIdAndTamanhoAndEmail(produtoId, t, email)) {
			return "Você já está na lista: avisamos assim que o tamanho " + t + " chegar.";
		}
		if (repositorio.countByEmail(email) >= MAX_POR_EMAIL) {
			throw new IllegalArgumentException("Este e-mail já tem " + MAX_POR_EMAIL + " avisos esperando. Aguarde algum chegar.");
		}
		repositorio.save(new AvisoEstoque(produtoId, t, email));
		return "Combinado! Avisamos em " + email + " quando o tamanho " + t + " chegar.";
	}

	public long pendentes(Long produtoId) {
		return repositorio.countByProdutoId(produtoId);
	}

	/** Depois que a reposição foi gravada: manda os avisos daqueles tamanhos e apaga os enviados. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void aoRepor(ReposicaoEstoqueEvent evento) {
		if (evento.tamanhos().isEmpty() || !envioEmail.configurado()) {
			if (!evento.tamanhos().isEmpty()) {
				LOG.warn("Avisos de reposição não enviados: SMTP não configurado (ficam guardados).");
			}
			return;
		}
		Produto produto = produtoRepository.findById(evento.produtoId()).orElse(null);
		if (produto == null) {
			return;
		}
		List<AvisoEstoque> avisos = repositorio.findAllByProdutoIdAndTamanhoIn(evento.produtoId(), evento.tamanhos());
		for (AvisoEstoque a : avisos) {
			envioEmail.enviar(mensagem(produto, a.getTamanho(), a.getEmail()));
		}
		repositorio.deleteAll(avisos);
	}

	MensagemEmail mensagem(Produto produto, String tamanho, String email) {
		String link = urlBase + "/detalhes/" + produto.getId();
		String nome = produto.getNome();
		String assunto = "Chegou! " + nome + " (" + tamanho + ") está de volta";
		String texto = "Oi! O tamanho " + tamanho + " de " + nome + " voltou ao estoque.\n\nCorre que costuma acabar rápido: "
				+ link + "\n\nVocê recebeu este e-mail porque pediu para ser avisado na página do produto. "
				+ "Este é o único aviso: seu e-mail já saiu da lista.";
		String n = HtmlUtils.htmlEscape(nome);
		String html = "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:auto;color:#171717\">"
				+ "<h2 style=\"margin:0 0 12px\">Chegou o seu tamanho!</h2>"
				+ "<p>O tamanho <strong>" + HtmlUtils.htmlEscape(tamanho) + "</strong> de <strong>" + n
				+ "</strong> voltou ao estoque.</p>"
				+ "<p><a href=\"" + HtmlUtils.htmlEscape(link) + "\" style=\"display:inline-block;padding:12px 22px;background:#0a0a0a;"
				+ "color:#fff;text-decoration:none;font-weight:bold\">Ver o produto</a></p>"
				+ "<p style=\"color:#666;font-size:12px\">Você pediu este aviso na página do produto. É o único e-mail: seu endereço já saiu da lista.</p></div>";
		return new MensagemEmail(email, assunto, texto, html);
	}
}
