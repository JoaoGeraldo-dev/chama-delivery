package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.ZonaEntrega;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ZonaEntregaRepository extends JpaRepository<ZonaEntrega, Long> {
    List<ZonaEntrega> findByAtivoTrueOrderByCidadeAscBairroAsc();
    List<ZonaEntrega> findAllByOrderByCidadeAscBairroAsc();
}
