package com.clubedelivery.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "promotions")
@Getter
@Setter
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "establishment_id", nullable = false)
    private Establishment establishment;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 500)
    private String description;

    @Column(name = "discount_percent", nullable = false)
    private Integer discountPercent;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /** null = ilimitado. */
    @Column(name = "max_redemptions")
    private Integer maxRedemptions;

    @Column(name = "redeemed_count", nullable = false)
    private int redeemedCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PromotionStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    // Status efetivo: ACTIVE com prazo vencido vira EXPIRED.
    public PromotionStatus effectiveStatus(Instant now) {
        if (status == PromotionStatus.EXPIRED
                || (status == PromotionStatus.ACTIVE && !expiresAt.isAfter(now))) {
            return PromotionStatus.EXPIRED;
        }
        return status;
    }

    // Pode ser resgatada agora: ativa, dentro do periodo e com saldo de resgates.
    public boolean isAvailableAt(Instant now) {
        return status == PromotionStatus.ACTIVE
                && !startsAt.isAfter(now)
                && expiresAt.isAfter(now)
                && (maxRedemptions == null || redeemedCount < maxRedemptions);
    }
}
