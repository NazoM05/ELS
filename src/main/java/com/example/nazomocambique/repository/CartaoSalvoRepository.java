package com.example.nazomocambique.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.nazomocambique.model.CartaoSalvo;

public interface CartaoSalvoRepository extends JpaRepository<CartaoSalvo, Long> {

	/** Padrão primeiro, depois do mais antigo para o mais novo. */
	List<CartaoSalvo> findByUsuarioIdOrderByPadraoDescCriadoEmAscIdAsc(Long usuarioId);

	/** Sempre buscar pelo dono: ninguém acessa o cartão de outra conta trocando o id na tela. */
	Optional<CartaoSalvo> findByIdAndUsuarioId(Long id, Long usuarioId);

	long countByUsuarioId(Long usuarioId);

	boolean existsByUsuarioIdAndBandeiraAndFinalCartaoAndMesValidadeAndAnoValidade(Long usuarioId, String bandeira,
			String finalCartao, String mesValidade, String anoValidade);
}
