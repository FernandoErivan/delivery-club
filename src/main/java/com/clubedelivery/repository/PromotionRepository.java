package com.clubedelivery.repository;

import com.clubedelivery.model.Promotion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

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
}
