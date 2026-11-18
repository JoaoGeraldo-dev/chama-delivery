package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.ComboComponente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComboComponenteRepository extends JpaRepository<ComboComponente, Long> {
    boolean existsByProdutoId(Long produtoId);
}
