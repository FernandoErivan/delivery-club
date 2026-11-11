package com.clubedelivery.dto;

import com.clubedelivery.model.Coupon;
import com.clubedelivery.model.CouponStatus;

import java.time.Instant;

public record CouponResponse(
        Long id,
        String code,
        CouponStatus status,
        boolean usable,
        PromotionSummary promotion,
        Instant redeemedAt,
        Instant usedAt
) {

    public record PromotionSummary(Long id, String title, int discountPercent, Instant expiresAt,
                                   Long establishmentId, String establishmentName) {
    }

    // Deve ser chamado dentro de transação (acessa promoção e estabelecimento, que sao LAZY).
    public static CouponResponse from(Coupon c, Instant usedAt, Instant now) {
        var p = c.getPromotion();
        var e = p.getEstablishment();
        return new CouponResponse(
                c.getId(),
                c.getCode(),
                c.effectiveStatus(now),
                c.isUsableAt(now),
                new PromotionSummary(p.getId(), p.getTitle(), p.getDiscountPercent(), p.getExpiresAt(),
                        e.getId(), e.getName()),
                c.getCreatedAt(),
                usedAt);
    }
}
