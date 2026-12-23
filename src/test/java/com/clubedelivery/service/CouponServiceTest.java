package com.clubedelivery.service;

import com.clubedelivery.dto.CouponResponse;
import com.clubedelivery.exception.BusinessException;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Coupon;
import com.clubedelivery.model.CouponStatus;
import com.clubedelivery.model.CouponUsage;
import com.clubedelivery.model.Establishment;
import com.clubedelivery.model.Promotion;
import com.clubedelivery.model.PromotionStatus;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.CouponUsageRepository;
import com.clubedelivery.repository.PromotionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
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
class CouponServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");
    private static final String EMAIL = "ana@exemplo.com";

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponUsageRepository couponUsageRepository;

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private UserService userService;

    private CouponService service;

    @BeforeEach
    void setUp() {
        service = new CouponService(couponRepository, couponUsageRepository, promotionRepository,
                userService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    // ------------------------------------------------------------ helpers

    private static User user(Long id) {
        User u = new User();
        u.setId(id);
        u.setEmail(EMAIL);
        return u;
    }

    private static Promotion promotion(PromotionStatus status, Instant startsAt, Instant expiresAt) {
        Establishment e = new Establishment();
        e.setId(1L);
        e.setName("Pizzaria Napoli");
        e.setCategory("Pizzaria");

        Promotion p = new Promotion();
        p.setId(5L);
        p.setEstablishment(e);
        p.setTitle("Pizza em dobro");
        p.setDiscountPercent(30);
        p.setStatus(status);
        p.setStartsAt(startsAt);
        p.setExpiresAt(expiresAt);
        return p;
    }

    private static Promotion activePromotion() {
        return promotion(PromotionStatus.ACTIVE, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(7)));
    }

    private static Coupon coupon(User owner, CouponStatus status, Promotion promotion) {
        Coupon c = new Coupon();
        c.setId(10L);
        c.setCode("ABCDE-FGHJK");
        c.setUser(owner);
        c.setPromotion(promotion);
        c.setStatus(status);
        return c;
    }

    private void givenLoggedUser() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user(1L)));
    }

    // ------------------------------------------------------------ redeem

    @Test
    void redeemShouldReserveStockAndCreateCoupon() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(activePromotion()));
        when(couponRepository.existsByUserIdAndPromotionId(1L, 5L)).thenReturn(false);
        when(promotionRepository.tryIncrementRedeemed(5L, NOW)).thenReturn(1);
        when(couponRepository.saveAndFlush(any(Coupon.class))).thenAnswer(inv -> {
            Coupon c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        CouponResponse response = service.redeem(EMAIL, 5L);

        assertThat(response.code()).matches("^[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}$");
        assertThat(response.status()).isEqualTo(CouponStatus.AVAILABLE);
        assertThat(response.usable()).isTrue();
        assertThat(response.usedAt()).isNull();
        assertThat(response.promotion().title()).isEqualTo("Pizza em dobro");
        verify(promotionRepository).tryIncrementRedeemed(5L, NOW);
    }

    @Test
    void redeemShouldRejectSecondRedeemOfSamePromotion() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(activePromotion()));
        when(couponRepository.existsByUserIdAndPromotionId(1L, 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.redeem(EMAIL, 5L)).isInstanceOf(ConflictException.class);
        verify(promotionRepository, never()).tryIncrementRedeemed(any(), any());
        verify(couponRepository, never()).saveAndFlush(any(Coupon.class));
    }

    @Test
    void redeemShouldFailWhenStockIsGone() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(activePromotion()));
        when(couponRepository.existsByUserIdAndPromotionId(1L, 5L)).thenReturn(false);
        when(promotionRepository.tryIncrementRedeemed(5L, NOW)).thenReturn(0);

        assertThatThrownBy(() -> service.redeem(EMAIL, 5L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("esgotada");
        verify(couponRepository, never()).saveAndFlush(any(Coupon.class));
    }

    @Test
    void redeemShouldHidePausedPromotion() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(promotion(PromotionStatus.PAUSED,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(7)))));

        assertThatThrownBy(() -> service.redeem(EMAIL, 5L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void redeemShouldRejectExpiredPromotion() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(promotion(PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(10)), NOW.minus(Duration.ofDays(1)))));

        assertThatThrownBy(() -> service.redeem(EMAIL, 5L)).isInstanceOf(BusinessException.class);
        verify(promotionRepository, never()).tryIncrementRedeemed(any(), any());
    }

    @Test
    void redeemShouldTurnRaceConditionIntoConflict() {
        givenLoggedUser();
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(activePromotion()));
        when(couponRepository.existsByUserIdAndPromotionId(1L, 5L)).thenReturn(false);
        when(promotionRepository.tryIncrementRedeemed(5L, NOW)).thenReturn(1);
        when(couponRepository.saveAndFlush(any(Coupon.class)))
                .thenThrow(new DataIntegrityViolationException("uk_coupons_user_promotion"));

        assertThatThrownBy(() -> service.redeem(EMAIL, 5L)).isInstanceOf(ConflictException.class);
    }

    // ------------------------------------------------------------ use

    @Test
    void useShouldMarkCouponAsUsedAndRegisterUsage() {
        givenLoggedUser();
        Coupon c = coupon(user(1L), CouponStatus.AVAILABLE, activePromotion());
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(Optional.of(c));
        when(couponRepository.markAsUsed(10L)).thenReturn(1);

        CouponResponse response = service.use(EMAIL, "  abcde-fghjk ");

        assertThat(response.status()).isEqualTo(CouponStatus.USED);
        assertThat(response.usable()).isFalse();
        assertThat(response.usedAt()).isEqualTo(NOW);
        verify(couponUsageRepository).save(any(CouponUsage.class));
    }

    @Test
    void useShouldTreatCouponOfAnotherUserAsNotFound() {
        givenLoggedUser();
        Coupon c = coupon(user(2L), CouponStatus.AVAILABLE, activePromotion());
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.use(EMAIL, "ABCDE-FGHJK"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(couponRepository, never()).markAsUsed(any());
    }

    @Test
    void useShouldRejectAlreadyUsedCoupon() {
        givenLoggedUser();
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(
                Optional.of(coupon(user(1L), CouponStatus.USED, activePromotion())));

        assertThatThrownBy(() -> service.use(EMAIL, "ABCDE-FGHJK"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já utilizado");
        verify(couponUsageRepository, never()).save(any(CouponUsage.class));
    }

    @Test
    void useShouldRejectCouponOfExpiredPromotion() {
        givenLoggedUser();
        Promotion expired = promotion(PromotionStatus.ACTIVE,
                NOW.minus(Duration.ofDays(10)), NOW.minus(Duration.ofDays(1)));
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(
                Optional.of(coupon(user(1L), CouponStatus.AVAILABLE, expired)));

        assertThatThrownBy(() -> service.use(EMAIL, "ABCDE-FGHJK"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expirado");
    }

    @Test
    void useShouldRejectCouponOfPausedPromotion() {
        givenLoggedUser();
        Promotion paused = promotion(PromotionStatus.PAUSED,
                NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(7)));
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(
                Optional.of(coupon(user(1L), CouponStatus.AVAILABLE, paused)));

        assertThatThrownBy(() -> service.use(EMAIL, "ABCDE-FGHJK"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("pausada");
    }

    @Test
    void useShouldFailWhenAnotherRequestUsedTheCouponFirst() {
        givenLoggedUser();
        when(couponRepository.findByCode("ABCDE-FGHJK")).thenReturn(
                Optional.of(coupon(user(1L), CouponStatus.AVAILABLE, activePromotion())));
        when(couponRepository.markAsUsed(10L)).thenReturn(0);

        assertThatThrownBy(() -> service.use(EMAIL, "ABCDE-FGHJK")).isInstanceOf(BusinessException.class);
        verify(couponUsageRepository, never()).save(any(CouponUsage.class));
    }

    // ------------------------------------------------------------ list

    @Test
    void findMineShouldRejectUnknownSortField() {
        assertThatThrownBy(() -> service.findMine(EMAIL, null, PageRequest.of(0, 10, Sort.by("string"))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("string");
    }

    @Test
    void generatedCodesShouldBeDistinct() {
        assertThat(CouponService.generateCode()).isNotEqualTo(CouponService.generateCode());
    }
}
