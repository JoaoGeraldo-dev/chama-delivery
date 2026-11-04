package com.chamadelivery.backend.repository;

import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.model.Role;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.email=:email")
    Optional<Usuario> findByEmailForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.recuperacaoTokenHash = :hash")
    Optional<Usuario> findByRecuperacaoTokenHashForUpdate(@Param("hash") String hash);

    // Bloqueia o usuário enquanto o ADMIN revoga suas permissões, dentro de uma transação.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> findByIdForUpdate(@Param("id") Long id);

    boolean existsByEmail(String email);
    long countByRole(Role role);
    List<Usuario> findByRoleOrderByNomeAsc(Role role);
}
