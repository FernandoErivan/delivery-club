package com.clubedelivery.dto;

import com.clubedelivery.model.Promotion;
import com.clubedelivery.model.PromotionStatus;

import java.time.Instant;

public record PromotionResponse(
        Long id,
        EstablishmentSummary establishment,
        String title,
        String description,
        int discountPercent,
        Instant startsAt,
        Instant expiresAt,
        Integer maxRedemptions,
        Integer remainingRedemptions,
        PromotionStatus status,
        boolean available
) {

    public record EstablishmentSummary(Long id, String name, String category, String imageUrl) {
    }

    public static PromotionResponse from(Promotion p, Instant now) {
        var e = p.getEstablishment();
        Integer remaining = p.getMaxRedemptions() == null
                ? null
                : Math.max(0, p.getMaxRedemptions() - p.getRedeemedCount());

        return new PromotionResponse(
                p.getId(),
                new EstablishmentSummary(e.getId(), e.getName(), e.getCategory(), e.getImageUrl()),
                p.getTitle(),
                p.getDescription(),
                p.getDiscountPercent(),
                p.getStartsAt(),
                p.getExpiresAt(),
                p.getMaxRedemptions(),
                remaining,
                p.effectiveStatus(now),
                p.isAvailableAt(now));
    }
}
