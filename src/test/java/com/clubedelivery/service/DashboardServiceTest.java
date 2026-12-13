package com.clubedelivery.service;

import com.clubedelivery.dto.DashboardResponse;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.model.Role;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.CouponUsageRepository;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import com.clubedelivery.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private EstablishmentRepository establishmentRepository;

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponUsageRepository couponUsageRepository;

    private DashboardService service;

    @BeforeEach
    void setUp() {
        service = new DashboardService(userRepository, establishmentRepository, promotionRepository, couponRepository,
                couponUsageRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static CouponRepository.PromotionRanking row(Long id, String title, String establishment,
                                                         long redemptions, long usages) {
        return new CouponRepository.PromotionRanking() {
            public Long getPromotionId() { return id; }
            public String getTitle() { return title; }
            public String getEstablishmentName() { return establishment; }
            public Long getRedemptions() { return redemptions; }
            public Long getUsages() { return usages; }
        };
    }

    @Test
    void dashboardShouldAggregateIndicatorsAndRanking() {
        when(userRepository.countByRole(Role.USER)).thenReturn(12L);
        when(establishmentRepository.count()).thenReturn(6L);
        when(promotionRepository.countActiveAt(NOW)).thenReturn(3L);
        when(couponRepository.count()).thenReturn(40L);
        when(couponUsageRepository.count()).thenReturn(10L);
        when(couponRepository.findTopPromotions(PageRequest.of(0, 5))).thenReturn(List.of(
                row(7L, "Pizza em dobro", "Pizzaria Napoli", 25, 8),
                row(9L, "Frete grátis", "Burger House", 15, 2)));

        DashboardResponse response = service.getDashboard(5);

        assertThat(response.generatedAt()).isEqualTo(NOW);
        assertThat(response.totalUsers()).isEqualTo(12L);
        assertThat(response.totalEstablishments()).isEqualTo(6L);
        assertThat(response.activePromotions()).isEqualTo(3L);
        assertThat(response.couponsRedeemed()).isEqualTo(40L);
        assertThat(response.couponsUsed()).isEqualTo(10L);
        assertThat(response.conversionRatePercent()).isEqualTo(25.0);
        assertThat(response.topPromotions()).hasSize(2);
        assertThat(response.topPromotions().get(0).title()).isEqualTo("Pizza em dobro");
        assertThat(response.topPromotions().get(0).redemptions()).isEqualTo(25L);
        assertThat(response.topPromotions().get(0).usages()).isEqualTo(8L);
    }

    @Test
    void conversionRateShouldBeZeroWhenThereAreNoCoupons() {
        when(couponRepository.count()).thenReturn(0L);
        when(couponUsageRepository.count()).thenReturn(0L);
        when(couponRepository.findTopPromotions(PageRequest.of(0, 5))).thenReturn(List.of());

        DashboardResponse response = service.getDashboard(5);

        assertThat(response.conversionRatePercent()).isEqualTo(0.0);
        assertThat(response.topPromotions()).isEmpty();
    }

    @Test
    void conversionRateShouldRoundToOneDecimal() {
        assertThat(DashboardService.conversionRate(1, 3)).isEqualTo(33.3);
        assertThat(DashboardService.conversionRate(2, 3)).isEqualTo(66.7);
        assertThat(DashboardService.conversionRate(3, 3)).isEqualTo(100.0);
    }

    @Test
    void topShouldBeBetweenOneAndTwenty() {
        assertThatThrownBy(() -> service.getDashboard(0)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getDashboard(21)).isInstanceOf(InvalidRequestException.class);
    }
}
