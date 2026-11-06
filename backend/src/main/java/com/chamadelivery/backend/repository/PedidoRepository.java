package com.chamadelivery.backend.repository;
import com.chamadelivery.backend.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import com.chamadelivery.backend.model.PedidoStatus;
import com.chamadelivery.backend.model.StatusPagamento;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.asaasPagamentoId=:id")
    Optional<Pedido> findByAsaasPagamentoIdForUpdate(@Param("id") String id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.mpPagamentoId = :id")
    Optional<Pedido> findByMpPagamentoIdForUpdate(@Param("id") String id);
    Optional<Pedido> findByUsuarioIdAndCheckoutToken(Long usuarioId, String checkoutToken);
    // Limite explícito de consultas remotas durante cada rodada de reconciliação.
    @Query("select p.id from Pedido p where p.formaPagamento = :forma " +
           "and p.statusPagamento in :status and p.mpPreferenciaId like 'ORD%' " +
           "order by p.dataCriacao asc")
    List<Long> listarOrdersPendentes(@Param("forma") com.chamadelivery.backend.model.FormaPagamento forma,
                                      @Param("status") List<StatusPagamento> status,
                                      Pageable limite);
    @EntityGraph(attributePaths = {"itens", "itens.produto", "usuario"})
    List<Pedido> findByUsuarioIdOrderByDataCriacaoDesc(Long usuarioId);
    @EntityGraph(attributePaths = {"itens", "itens.produto", "usuario"})
    List<Pedido> findAllByOrderByDataCriacaoDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") Long id);
    // A listagem do entregador consulta somente o usuário do JWT e ignora cancelados.
    @EntityGraph(attributePaths = {"itens", "itens.produto", "usuario", "entregador"})
    List<Pedido> findByEntregadorIdAndStatusNotOrderByDataCriacaoDesc(Long entregadorId, PedidoStatus status);
    @EntityGraph(attributePaths = {"itens"})
    @Query("select distinct p from Pedido p where p.statusPagamento = :status " +
           "and coalesce(p.pagamentoEm, p.dataCriacao) >= :inicio " +
           "and coalesce(p.pagamentoEm, p.dataCriacao) < :fim")
    List<Pedido> buscarPagosNoIntervalo(@Param("status") StatusPagamento status,
                                        @Param("inicio") LocalDateTime inicio,
                                        @Param("fim") LocalDateTime fim);
    @Override
    @EntityGraph(attributePaths = {"itens", "itens.produto", "usuario"})
    Optional<Pedido> findById(Long id);
}
