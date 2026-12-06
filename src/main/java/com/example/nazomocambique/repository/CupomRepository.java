package com.example.nazomocambique.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.nazomocambique.model.Cupom;

import jakarta.persistence.LockModeType;

public interface CupomRepository extends JpaRepository<Cupom, Long> {

	Optional<Cupom> findByCodigo(String codigo);

	boolean existsByCodigo(String codigo);

	List<Cupom> findAllByOrderByCriadoEmDesc();

	/** Trava o cupom até o fim da compra: duas compras simultâneas não estouram o limite de usos. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Cupom c where c.codigo = :codigo")
	Optional<Cupom> buscarParaUsar(@Param("codigo") String codigo);
}
