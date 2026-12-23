package com.clubedelivery.service;

import com.clubedelivery.dto.PromotionRequest;
import com.clubedelivery.dto.PromotionResponse;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Establishment;
import com.clubedelivery.model.Promotion;
import com.clubedelivery.model.PromotionStatus;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private EstablishmentRepository establishmentRepository;

    @Mock
    private CouponRepository couponRepository;

    private PromotionService service;

    @BeforeEach
    void setUp() {
        service = new PromotionService(promotionRepository, establishmentRepository, couponRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Establishment establishment() {
        Establishment e = new Establishment();
        e.setId(1L);
        e.setName("Pizzaria Napoli");
        e.setCategory("Pizzaria");
        return e;
    }

    private static Promotion promotion(Long id, PromotionStatus status, Instant startsAt, Instant expiresAt) {
        Promotion p = new Promotion();
        p.setId(id);
        p.setEstablishment(establishment());
        p.setTitle("Pizza em dobro");
        p.setDiscountPercent(30);
        p.setStartsAt(startsAt);
        p.setExpiresAt(expiresAt);
        p.setStatus(status);
        return p;
    }

    private static PromotionRequest request(Instant startsAt, Instant expiresAt, Integer max, PromotionStatus status) {
        return new PromotionRequest(1L, "  Pizza em dobro ", "Só hoje", 30, startsAt, expiresAt, max, status);
    }

    @Test
    void createShouldDefaultToActiveAndReturnAvailablePromotion() {
        when(establishmentRepository.findById(1L)).thenReturn(Optional.of(establishment()));
        when(promotionRepository.save(any(Promotion.class))).thenAnswer(inv -> {
            Promotion p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        PromotionResponse response = service.create(
                request(NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(7)), 50, null));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Pizza em dobro");
        assertThat(response.status()).isEqualTo(PromotionStatus.ACTIVE);
        assertThat(response.available()).isTrue();
        assertThat(response.remainingRedemptions()).isEqualTo(50);
        assertThat(response.establishment().name()).isEqualTo("Pizzaria Napoli");
    }

    @Test
    void createShouldRejectUnknownEstablishment() {
        when(establishmentRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(
                request(NOW, NOW.plus(Duration.ofDays(1)), null, null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Estabelecimento");
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void createShouldRejectEndBeforeStart() {
        when(establishmentRepository.findById(1L)).thenReturn(Optional.of(establishment()));

        assertThatThrownBy(() -> service.create(
                request(NOW.plus(Duration.ofDays(2)), NOW.plus(Duration.ofDays(1)), null, null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("posterior");
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void updateShouldRejectMaxRedemptionsBelowAlreadyRedeemed() {
        Promotion existing = promotion(5L, PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        existing.setMaxRedemptions(10);
        existing.setRedeemedCount(5);
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(establishmentRepository.findById(1L)).thenReturn(Optional.of(establishment()));

        assertThatThrownBy(() -> service.update(5L,
                request(NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)), 3, null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("máxima");
    }

    @Test
    void updateShouldKeepCurrentStatusWhenRequestStatusIsNull() {
        Promotion existing = promotion(5L, PromotionStatus.PAUSED,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(establishmentRepository.findById(1L)).thenReturn(Optional.of(establishment()));

        PromotionResponse response = service.update(5L,
                request(NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)), null, null));

        assertThat(response.status()).isEqualTo(PromotionStatus.PAUSED);
        assertThat(response.available()).isFalse();
    }

    @Test
    void publicDetailShouldHidePausedPromotion() {
        when(promotionRepository.findById(7L)).thenReturn(Optional.of(promotion(7L, PromotionStatus.PAUSED,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)))));

        assertThatThrownBy(() -> service.findPublicById(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void publicDetailShouldHideNotYetStartedPromotion() {
        when(promotionRepository.findById(7L)).thenReturn(Optional.of(promotion(7L, PromotionStatus.ACTIVE,
                NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)))));

        assertThatThrownBy(() -> service.findPublicById(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void activePromotionPastDeadlineShouldBeReportedAsExpired() {
        when(promotionRepository.findById(8L)).thenReturn(Optional.of(promotion(8L, PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(10)), NOW.minus(Duration.ofDays(1)))));

        PromotionResponse response = service.findPublicById(8L);

        assertThat(response.status()).isEqualTo(PromotionStatus.EXPIRED);
        assertThat(response.available()).isFalse();
    }

    @Test
    void soldOutPromotionShouldNotBeAvailable() {
        Promotion p = promotion(9L, PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        p.setMaxRedemptions(10);
        p.setRedeemedCount(10);
        when(promotionRepository.findById(9L)).thenReturn(Optional.of(p));

        PromotionResponse response = service.findPublicById(9L);

        assertThat(response.available()).isFalse();
        assertThat(response.remainingRedemptions()).isZero();
    }

    @Test
    void listShouldRejectUnknownSortField() {
        assertThatThrownBy(() -> service.findPublic(null, null, null, PageRequest.of(0, 10, Sort.by("string"))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("string");
    }

    @Test
    void updateStatusShouldPauseWithoutNeedingOtherFields() {
        Promotion existing = promotion(5L, PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(existing));

        PromotionResponse response = service.updateStatus(5L, PromotionStatus.PAUSED);

        assertThat(response.status()).isEqualTo(PromotionStatus.PAUSED);
        assertThat(response.available()).isFalse();
        assertThat(existing.getTitle()).isEqualTo("Pizza em dobro");
    }

    @Test
    void updateStatusShouldFailWhenPromotionDoesNotExist() {
        when(promotionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(99L, PromotionStatus.PAUSED))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteShouldBeBlockedWhenPromotionHasCoupons() {
        Promotion p = promotion(3L, PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(5)));
        when(promotionRepository.findById(3L)).thenReturn(Optional.of(p));
        when(couponRepository.existsByPromotionId(3L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(3L)).isInstanceOf(ConflictException.class);
        verify(promotionRepository, never()).delete(any(Promotion.class));
    }
}
