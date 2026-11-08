package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.ItemPedidoComponente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemPedidoComponenteRepository extends JpaRepository<ItemPedidoComponente, Long> {
    boolean existsByProdutoId(Long produtoId);
}
