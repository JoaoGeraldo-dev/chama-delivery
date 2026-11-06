package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.NotificacaoCliente;
import com.chamadelivery.backend.model.StatusEmailNotificacao;
import com.chamadelivery.backend.model.TipoNotificacao;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface NotificacaoClienteRepository extends JpaRepository<NotificacaoCliente, Long> {
    boolean existsByPedidoIdAndTipo(Long pedidoId, TipoNotificacao tipo);
    @Query("select n from NotificacaoCliente n join fetch n.usuario where n.id = :id")
    Optional<NotificacaoCliente> buscarParaEmail(@Param("id") Long id);
    List<NotificacaoCliente> findTop50ByUsuarioIdOrderByCriadaEmDesc(Long usuarioId);
    long countByUsuarioIdAndLidaEmIsNull(Long usuarioId);
    Optional<NotificacaoCliente> findByIdAndUsuarioId(Long id, Long usuarioId);

    @Modifying @Transactional
    @Query("update NotificacaoCliente n set n.lidaEm = CURRENT_TIMESTAMP where n.usuario.id = :uid and n.lidaEm is null")
    int marcarTodasLidas(@Param("uid") Long usuarioId);

    @Query("select n.id from NotificacaoCliente n where n.statusEmail in :status and n.tentativasEmail < :maximo order by n.id")
    List<Long> proximosEmails(@Param("status") List<StatusEmailNotificacao> status,
                              @Param("maximo") int maximo, Pageable limite);

    @Modifying @Transactional
    @Query("update NotificacaoCliente n set n.statusEmail = :enviando, n.tentativasEmail = n.tentativasEmail + 1 " +
           "where n.id = :id and n.statusEmail in :status and n.tentativasEmail < :maximo")
    int reservarEmail(@Param("id") Long id, @Param("enviando") StatusEmailNotificacao enviando,
                     @Param("status") List<StatusEmailNotificacao> status, @Param("maximo") int maximo);

    @Modifying @Transactional
    @Query("update NotificacaoCliente n set n.statusEmail = :status where n.id = :id and n.statusEmail = :enviando")
    int finalizarEmail(@Param("id") Long id, @Param("status") StatusEmailNotificacao status,
                      @Param("enviando") StatusEmailNotificacao enviando);
}
