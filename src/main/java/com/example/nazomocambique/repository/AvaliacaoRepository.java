package com.example.nazomocambique.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.nazomocambique.model.Avaliacao;
import com.example.nazomocambique.model.Avaliacao.Situacao;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

	List<Avaliacao> findAllByProdutoIdAndSituacaoOrderByCriadoEmDesc(Long produtoId, Situacao situacao);

	List<Avaliacao> findAllBySituacaoOrderByCriadoEmAsc(Situacao situacao);

	List<Avaliacao> findTop30BySituacaoNotOrderByCriadoEmDesc(Situacao situacao);

	Optional<Avaliacao> findByProdutoIdAndUsuarioId(Long produtoId, Long usuarioId);

	long countBySituacao(Situacao situacao);

	/** Mantém nota e métricas, mas remove nome público e texto livre que pode conter dados pessoais. */
	@Modifying
	@Query("update Avaliacao a set a.nomeExibicao = 'Cliente', a.comentario = null where a.usuarioId = :usuarioId")
	int anonimizarPorUsuarioId(@Param("usuarioId") Long usuarioId);

	/** Média e quantidade das aprovadas de um produto: [media, total]. */
	@Query("select avg(a.nota), count(a) from Avaliacao a where a.produtoId = :produtoId and a.situacao = :situacao")
	List<Object[]> resumo(@Param("produtoId") Long produtoId, @Param("situacao") Situacao situacao);

	/** O cliente recebeu algum pedido com esse produto? (só quem recebeu pode avaliar) */
	@Query("""
			select count(i) > 0 from ItemPedido i
			where i.produto.id = :produtoId and i.pedido.usuario.id = :usuarioId
			  and i.pedido.status = com.example.nazomocambique.model.StatusPedido.ENTREGUE
			""")
	boolean recebeu(@Param("produtoId") Long produtoId, @Param("usuarioId") Long usuarioId);
}
