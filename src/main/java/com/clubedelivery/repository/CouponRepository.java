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

import java.util.List;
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
     // Retorna 0 se outra requisição já usou o cupom (evita uso duplo simultaneo).

    @Modifying
    @Query("""
            update Coupon c set c.status = com.clubedelivery.model.CouponStatus.USED
            where c.id = :id and c.status = com.clubedelivery.model.CouponStatus.AVAILABLE
            """)
    int markAsUsed(@Param("id") Long id);

    // Linha do ranking de promoções (projeção).
    interface PromotionRanking {
        Long getPromotionId();

        String getTitle();

        String getEstablishmentName();

        Long getRedemptions();

        Long getUsages();
    }

    // Promocoes mais resgatadas, com quantos cupons já foram usados. O limite vem do Pageable.
    @Query("""
            select p.id as promotionId, p.title as title, e.name as establishmentName,
                   count(c.id) as redemptions,
                   count(case when c.status = com.clubedelivery.model.CouponStatus.USED then 1 end) as usages
            from Coupon c join c.promotion p join p.establishment e
            group by p.id, p.title, e.name
            order by count(c.id) desc, p.id asc
            """)
    List<PromotionRanking> findTopPromotions(Pageable pageable);
}
