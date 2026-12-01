package com.example.nazomocambique.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.nazomocambique.model.NotaFiscal;
import com.example.nazomocambique.model.StatusNotaFiscal;

public interface NotaFiscalRepository extends JpaRepository<NotaFiscal, Long> {

	Optional<NotaFiscal> findByPedidoId(Long pedidoId);

	@Query("select n from NotaFiscal n where n.pedido.codigo = :codigo")
	Optional<NotaFiscal> buscarPorCodigoPedido(@Param("codigo") String codigo);

	@Query("select n from NotaFiscal n where n.pedido.id = :pedidoId and n.pedido.usuario.id = :usuarioId")
	Optional<NotaFiscal> buscarDoCliente(@Param("pedidoId") Long pedidoId, @Param("usuarioId") Long usuarioId);

	List<NotaFiscal> findAllByStatusInAndCriadoEmAfter(Collection<StatusNotaFiscal> status, LocalDateTime desde);
}
