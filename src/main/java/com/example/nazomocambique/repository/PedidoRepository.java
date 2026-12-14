package com.example.nazomocambique.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.example.nazomocambique.model.FormaPagamento;
import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.StatusPedido;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

	Optional<Pedido> findByIdAndUsuarioId(Long id, Long usuarioId);

	List<Pedido> findAllByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

	Optional<Pedido> findByCodigo(String codigo);

	boolean existsByCodigo(String codigo);

	/** Trava o pedido para dois avisos do Asaas ao mesmo tempo não o confirmarem duas vezes. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Pedido p where p.codigo = :codigo")
	Optional<Pedido> buscarParaAtualizar(@Param("codigo") String codigo);

	List<Pedido> findAllByOrderByCriadoEmDescIdDesc();

	/** Quadro de separação: só as etapas pedidas, sem carregar o histórico inteiro. */
	List<Pedido> findAllByStatusNotInOrderByCriadoEmDescIdDesc(Collection<StatusPedido> fora);

	// Números do dashboard, contados no banco
	long countByStatusIn(Collection<StatusPedido> status);

	long countByStatusNotIn(Collection<StatusPedido> status);

	/** Códigos de todos os pedidos da conta (referências dos cadastros de cliente criados no Asaas por pedido). */
	@Query("select p.codigo from Pedido p where p.usuario.id = :usuarioId")
	List<String> codigosDaConta(@Param("usuarioId") Long usuarioId);

	/** Pedidos da conta que ainda não terminaram (usado para impedir o encerramento da conta no meio de uma compra). */
	List<Pedido> findByUsuarioIdAndStatusNotInOrderByIdAsc(Long usuarioId, Collection<StatusPedido> status);

	/** Pedidos da conta com troca/devolução ainda aberta (também impedem o encerramento). */
	@Query("select distinct s.pedido.codigo from SolicitacaoDevolucao s where s.pedido.usuario.id = :usuarioId and s.status in :status")
	List<String> codigosComDevolucaoEmAndamento(@Param("usuarioId") Long usuarioId, @Param("status") Collection<String> status);

	List<Pedido> findByUsuarioIdAndStatusOrderByIdAsc(Long usuarioId, StatusPedido status);

	@Query("select coalesce(sum(p.total), 0) from Pedido p where p.status not in :fora")
	BigDecimal somarTotalExceto(@Param("fora") Collection<StatusPedido> fora);

	List<Pedido> findTop6ByOrderByCriadoEmDescIdDesc();

	List<Pedido> findAllByEstornoStatusIsNotNullAndEstornoStatusNotOrderByCriadoEmDescIdDesc(String estornoStatus);

	/** Usos de um cupom (pedidos não cancelados). */
	long countByCupomCodigoAndStatusNot(String cupomCodigo, StatusPedido status);

	long countByCupomCodigoAndUsuarioIdAndStatusNot(String cupomCodigo, Long usuarioId, StatusPedido status);

	List<Pedido> findAllByCupomCodigoIsNotNull();

	List<Pedido> findAllByCupomCodigoOrderByCriadoEmDesc(String cupomCodigo);

	/** Pedidos com estorno em andamento ou com problema (reprocessamento e painel). */
	List<Pedido> findAllByEstornoStatusIn(java.util.Collection<String> status);

	/** Pedidos Pix que já têm cobrança no Asaas e ainda esperam pagamento (tarefa de sincronização). */
	List<Pedido> findAllByStatusAndFormaPagamentoAndAsaasPaymentIdIsNotNullAndCriadoEmAfter(StatusPedido status,
			FormaPagamento formaPagamento, LocalDateTime desde);

	// ---- Gestão de usuários (admin): totais por cliente numa consulta só, sem carregar os pedidos

	/** Quantidade de pedidos e data do último, por cliente. */
	@Query("select p.usuario.id as usuarioId, count(p) as totalPedidos, max(p.criadoEm) as ultimoPedidoEm "
			+ "from Pedido p group by p.usuario.id")
	List<ResumoPedidosUsuario> resumirPorUsuario();

	/** Soma dos totais dos pedidos nas etapas informadas, por cliente. */
	@Query("select p.usuario.id as usuarioId, sum(p.total) as totalGasto "
			+ "from Pedido p where p.status in :status group by p.usuario.id")
	List<GastoUsuario> somarGastoPorUsuario(@Param("status") Collection<StatusPedido> status);

	interface ResumoPedidosUsuario {
		Long getUsuarioId();

		Long getTotalPedidos();

		LocalDateTime getUltimoPedidoEm();
	}

	interface GastoUsuario {
		Long getUsuarioId();

		BigDecimal getTotalGasto();
	}

	List<Pedido> findAllByStatusAndAsaasPaymentIdIsNotNullAndCriadoEmAfter(StatusPedido status, LocalDateTime criadoEm);
}
