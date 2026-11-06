package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.CompraEstoque;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface CompraEstoqueRepository extends JpaRepository<CompraEstoque, Long> {
    List<CompraEstoque> findByDataCompraGreaterThanEqualAndDataCompraLessThanOrderByDataCompraDesc(
            LocalDateTime inicio, LocalDateTime fim);
}
