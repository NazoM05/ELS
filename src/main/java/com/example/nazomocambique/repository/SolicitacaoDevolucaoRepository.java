package com.example.nazomocambique.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.nazomocambique.model.SolicitacaoDevolucao;

public interface SolicitacaoDevolucaoRepository extends JpaRepository<SolicitacaoDevolucao, Long> {

	List<SolicitacaoDevolucao> findAllByPedidoIdOrderByCriadaEmDesc(Long pedidoId);

	boolean existsByPedidoIdAndStatusIn(Long pedidoId, Collection<String> status);

	Optional<SolicitacaoDevolucao> findByIdAndPedidoId(Long id, Long pedidoId);

	List<SolicitacaoDevolucao> findAllByStatusInOrderByCriadaEmAsc(Collection<String> status);
}
