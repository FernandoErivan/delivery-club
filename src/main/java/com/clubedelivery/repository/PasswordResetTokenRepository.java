package com.clubedelivery.repository;

import com.clubedelivery.model.PasswordResetToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    // Quantos pedidos o usuario fez desde o instante informado (limite de pedidos por hora).
    long countByUserIdAndCreatedAtAfter(Long userId, Instant since);


     // "Consome" o token de forma atomica: so atualiza se ainda nao foi usado e nao expirou.
     // Retorna 0 se o token ja foi usado (inclusive por outra requisicao simultanea) ou expirou.
    @Modifying
    @Query("update PasswordResetToken t set t.usedAt = :now "
            + "where t.id = :id and t.usedAt is null and t.expiresAt > :now")
    int markUsed(@Param("id") Long id, @Param("now") Instant now);

    // Invalida todos os links ainda ativos do usuario (um novo pedido substitui os anteriores).
    @Modifying
    @Query("update PasswordResetToken t set t.usedAt = :now where t.user.id = :userId and t.usedAt is null")
    int invalidateActiveTokens(@Param("userId") Long userId, @Param("now") Instant now);

    // Limpeza de registros antigos (o historico recente e mantido para o limite de pedidos).
    @Modifying
    @Query("delete from PasswordResetToken t where t.createdAt < :before")
    int deleteOlderThan(@Param("before") Instant before);
}
