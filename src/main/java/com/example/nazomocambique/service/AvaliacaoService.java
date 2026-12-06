package com.example.nazomocambique.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Avaliacao;
import com.example.nazomocambique.model.Avaliacao.Situacao;
import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;

/** Avaliações de produto: quem recebeu avalia, o admin aprova e a loja mostra média e comentários reais. */
@Service
public class AvaliacaoService {

	static final int MAX_COMENTARIO = 600;

	/** Média (1 casa) e total das avaliações aprovadas; total 0 = o produto ainda não tem avaliação. */
	public record Resumo(double media, long total) {
		public String mediaTexto() {
			return String.format(Locale.ROOT, "%.1f", media);
		}

		public String estrelas() {
			int cheias = (int) Math.round(media);
			return "★".repeat(cheias) + "☆".repeat(5 - cheias);
		}
	}

	/** O que a página do produto precisa saber sobre o cliente logado. */
	public record SituacaoCliente(boolean podeAvaliar, Avaliacao minha) {
	}

	private final AvaliacaoRepository repositorio;

	public AvaliacaoService(AvaliacaoRepository repositorio) {
		this.repositorio = repositorio;
	}

	public Resumo resumo(Long produtoId) {
		List<Object[]> r = repositorio.resumo(produtoId, Situacao.APROVADA);
		if (r.isEmpty() || r.get(0)[1] == null || ((Number) r.get(0)[1]).longValue() == 0) {
			return new Resumo(0, 0);
		}
		return new Resumo(((Number) r.get(0)[0]).doubleValue(), ((Number) r.get(0)[1]).longValue());
	}

	public List<Avaliacao> aprovadas(Long produtoId) {
		return repositorio.findAllByProdutoIdAndSituacaoOrderByCriadoEmDesc(produtoId, Situacao.APROVADA);
	}

	@Transactional(readOnly = true)
	public SituacaoCliente doCliente(Long produtoId, Usuario usuario) {
		if (usuario == null) {
			return new SituacaoCliente(false, null);
		}
		Avaliacao minha = repositorio.findByProdutoIdAndUsuarioId(produtoId, usuario.getId()).orElse(null);
		return new SituacaoCliente(minha == null && repositorio.recebeu(produtoId, usuario.getId()), minha);
	}

	/**
	 * Grava a avaliação do cliente (fica pendente até o admin aprovar).
	 * @throws IllegalArgumentException mensagem pronta para mostrar
	 */
	@Transactional
	public void avaliar(Long produtoId, Usuario usuario, int nota, String comentario) {
		if (nota < 1 || nota > 5) {
			throw new IllegalArgumentException("Escolha de 1 a 5 estrelas.");
		}
		String texto = comentario == null ? "" : comentario.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").strip();
		if (texto.length() > MAX_COMENTARIO) {
			throw new IllegalArgumentException("O comentário pode ter no máximo " + MAX_COMENTARIO + " caracteres.");
		}
		if (repositorio.findByProdutoIdAndUsuarioId(produtoId, usuario.getId()).isPresent()) {
			throw new IllegalArgumentException("Você já avaliou este produto.");
		}
		if (!repositorio.recebeu(produtoId, usuario.getId())) {
			throw new IllegalArgumentException("Só quem recebeu este produto pode avaliar.");
		}
		Avaliacao a = new Avaliacao();
		a.setProdutoId(produtoId);
		a.setUsuarioId(usuario.getId());
		a.setNomeExibicao(primeiroNome(usuario.getNome()));
		a.setNota(nota);
		a.setComentario(texto.isEmpty() ? null : texto);
		a.setSituacao(Situacao.PENDENTE);
		a.setCriadoEm(LocalDateTime.now());
		repositorio.save(a);
	}

	public List<Avaliacao> pendentes() {
		return repositorio.findAllBySituacaoOrderByCriadoEmAsc(Situacao.PENDENTE);
	}

	public List<Avaliacao> recentesModeradas() {
		return repositorio.findTop30BySituacaoNotOrderByCriadoEmDesc(Situacao.PENDENTE);
	}

	public long totalPendentes() {
		return repositorio.countBySituacao(Situacao.PENDENTE);
	}

	@Transactional
	public void moderar(Long id, boolean aprovar) {
		Avaliacao a = repositorio.findById(id).orElseThrow(() -> new IllegalArgumentException("Avaliação não encontrada."));
		a.setSituacao(aprovar ? Situacao.APROVADA : Situacao.RECUSADA);
	}

	static String primeiroNome(String nome) {
		if (nome == null || nome.isBlank()) {
			return "Cliente";
		}
		String p = nome.trim().split("\\s+")[0];
		return p.length() > 40 ? p.substring(0, 40) : p;
	}
}
