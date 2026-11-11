package com.clubedelivery.repository;

import com.clubedelivery.model.Promotion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface PromotionRepository
        extends JpaRepository<Promotion, Long>, JpaSpecificationExecutor<Promotion> {

    // Carrega o estabelecimento junto (evita N+1 ao montar a listagem).
    @Override
    @EntityGraph(attributePaths = "establishment")
    Page<Promotion> findAll(Specification<Promotion> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "establishment")
    Optional<Promotion> findById(Long id);

    boolean existsByEstablishmentId(Long establishmentId);

    // Promoções ativas agora: status ACTIVE e dentro do periodo (nao considera saldo de resgates).
    @Query("""
            select count(p) from Promotion p
            where p.status = com.clubedelivery.model.PromotionStatus.ACTIVE
              and p.startsAt <= :now and p.expiresAt > :now
            """)
    long countActiveAt(@Param("now") Instant now);


     // Reserva UM resgate de forma atomica. Uma unica instrução SQL valida status, periodo e saldo,
     // então duas requisicoes simultaneas nunca ultrapassam o limite. Retorna 0 se indisponivel.

    @Modifying
    @Query("""
            update Promotion p set p.redeemedCount = p.redeemedCount + 1
            where p.id = :id
              and p.status = com.clubedelivery.model.PromotionStatus.ACTIVE
              and p.startsAt <= :now and p.expiresAt > :now
              and (p.maxRedemptions is null or p.redeemedCount < p.maxRedemptions)
            """)
    int tryIncrementRedeemed(@Param("id") Long id, @Param("now") Instant now);
}
