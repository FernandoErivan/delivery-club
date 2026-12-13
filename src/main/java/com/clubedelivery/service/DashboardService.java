package com.clubedelivery.service;

import com.clubedelivery.dto.DashboardResponse;
import com.clubedelivery.dto.DashboardResponse.TopPromotion;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.model.Role;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.CouponUsageRepository;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import com.clubedelivery.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int MAX_TOP = 20;

    private final UserRepository userRepository;
    private final EstablishmentRepository establishmentRepository;
    private final PromotionRepository promotionRepository;
    private final CouponRepository couponRepository;
    private final CouponUsageRepository couponUsageRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(int top) {
        if (top < 1 || top > MAX_TOP) {
            throw new InvalidRequestException("O parâmetro 'top' deve estar entre 1 e " + MAX_TOP);
        }
        Instant now = Instant.now(clock);

        long redeemed = couponRepository.count();
        long used = couponUsageRepository.count();

        List<TopPromotion> ranking = couponRepository.findTopPromotions(PageRequest.of(0, top)).stream()
                .map(r -> new TopPromotion(r.getPromotionId(), r.getTitle(), r.getEstablishmentName(),
                        r.getRedemptions(), r.getUsages()))
                .toList();

        return new DashboardResponse(
                now,
                userRepository.countByRole(Role.USER), // administradores não entram na conta
                establishmentRepository.count(),
                promotionRepository.countActiveAt(now),
                redeemed,
                used,
                conversionRate(used, redeemed),
                ranking);
    }

    // Porcentagem com uma casa decimal; 0 quando ainda nao há cupons (evita divisão por zero).
    static double conversionRate(long used, long redeemed) {
        if (redeemed == 0) {
            return 0.0;
        }
        return Math.round(used * 1000.0 / redeemed) / 10.0;
    }
}
