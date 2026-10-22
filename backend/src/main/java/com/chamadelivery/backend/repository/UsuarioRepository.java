package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.model.Role;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);
    List<Usuario> findByRoleOrderByNomeAsc(Role role);
}
