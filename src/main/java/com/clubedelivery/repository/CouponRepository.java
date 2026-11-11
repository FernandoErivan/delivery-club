package com.clubedelivery.repository;

import com.clubedelivery.model.Coupon;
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

import java.util.Optional;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, Long>, JpaSpecificationExecutor<Coupon> {

    // Carrega promocao e estabelecimento junto (evita N+1 na listagem).
    @Override
    @EntityGraph(attributePaths = {"promotion", "promotion.establishment"})
    Page<Coupon> findAll(Specification<Coupon> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"promotion", "promotion.establishment"})
    Optional<Coupon> findByCode(String code);

    boolean existsByUserIdAndPromotionId(Long userId, Long promotionId);

    boolean existsByPromotionId(Long promotionId);


     // Marca como USED de forma atomica: so atualiza se ainda estiver AVAILABLE.
     // Retorna 0 se outra requisicao já usou o cupom (evita uso duplo simultaneo).

    @Modifying
    @Query("""
            update Coupon c set c.status = com.clubedelivery.model.CouponStatus.USED
            where c.id = :id and c.status = com.clubedelivery.model.CouponStatus.AVAILABLE
            """)
    int markAsUsed(@Param("id") Long id);
}
