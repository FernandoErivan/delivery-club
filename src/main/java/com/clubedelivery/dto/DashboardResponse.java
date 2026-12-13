package com.clubedelivery.dto;

import java.time.Instant;
import java.util.List;

public record DashboardResponse(
        Instant generatedAt,
        long totalUsers,
        // Estabelecimentos parceiros cadastrados (todos, com ou sem promoção).
        long totalEstablishments,
        long activePromotions,
        long couponsRedeemed,
        long couponsUsed,
        // Cupons usados / cupons resgatados, em porcentagem (0 a 100, uma casa decimal).
        double conversionRatePercent,
        List<TopPromotion> topPromotions
) {

    public record TopPromotion(Long promotionId, String title, String establishmentName,
                               long redemptions, long usages) {
    }
}
