package com.example.nazomocambique.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.nazomocambique.model.AvisoEstoque;

public interface AvisoEstoqueRepository extends JpaRepository<AvisoEstoque, Long> {

	boolean existsByProdutoIdAndTamanhoAndEmail(Long produtoId, String tamanho, String email);

	long countByEmail(String email);

	long countByProdutoId(Long produtoId);

	/** Remove inscrições de aviso vinculadas ao e-mail encerrado. */
	void deleteAllByEmailIgnoreCase(String email);

	List<AvisoEstoque> findAllByProdutoIdAndTamanhoIn(Long produtoId, java.util.Collection<String> tamanhos);
}
