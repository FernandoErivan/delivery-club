package com.clubedelivery.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "coupons")
@Getter
@Setter
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "promotion_id", nullable = false)
    private Promotion promotion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CouponStatus status;

    // Data do resgate.
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    // Status efetivo: AVAILABLE com promoção vencida vira EXPIRED.
    public CouponStatus effectiveStatus(Instant now) {
        if (status == CouponStatus.AVAILABLE && !promotion.getExpiresAt().isAfter(now)) {
            return CouponStatus.EXPIRED;
        }
        return status;
    }

    // Pode ser utilizado agora: não usado e com a promocao ativa (não pausada nem vencida).
    public boolean isUsableAt(Instant now) {
        return status == CouponStatus.AVAILABLE
                && promotion.effectiveStatus(now) == PromotionStatus.ACTIVE;
    }
}
