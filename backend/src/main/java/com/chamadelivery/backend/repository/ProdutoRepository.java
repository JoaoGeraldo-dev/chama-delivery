package com.chamadelivery.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.chamadelivery.backend.model.Produto;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

}
