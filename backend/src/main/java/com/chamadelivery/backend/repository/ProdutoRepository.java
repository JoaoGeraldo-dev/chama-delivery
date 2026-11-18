package com.chamadelivery.backend.repository;
import com.chamadelivery.backend.model.Produto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface ProdutoRepository extends JpaRepository<Produto, Long> {
    List<Produto> findByAtivoTrue();
    List<Produto> findAllByOrderByNomeAsc();
    // Evita que pedidos simultâneos vendam as últimas unidades duas vezes.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Produto p where p.id = :id")
    Optional<Produto> findByIdForUpdate(@Param("id") Long id);

    // UPDATE condicional é a proteção definitiva contra overselling em concorrência.
    // O banco verifica a quantidade com o lock exclusivo da própria atualização.
    @Modifying
    @Query("""
        update Produto p set p.estoque = p.estoque - :quantidade
        where p.id = :id and p.estoque >= :quantidade
          and p.ativo = true and (p.combo = false or p.combo is null)
        """)
    int debitarEstoqueSeDisponivel(@Param("id") Long id, @Param("quantidade") int quantidade);
}
