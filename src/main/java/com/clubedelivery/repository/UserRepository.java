package com.clubedelivery.repository;

import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRole(Role role);

    // Versao atual da senha; vazio se o usuario nao existe. Usada para recusar tokens anteriores a uma troca de senha.
    @Query("select u.passwordVersion from User u where u.email = :email")
    Optional<Integer> findPasswordVersionByEmail(@Param("email") String email);
}
