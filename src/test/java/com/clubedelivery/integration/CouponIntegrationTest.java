package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CouponIntegrationTest extends IntegrationTestBase {

    @Test
    void fullCouponLifecycle() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Ciclo-" + shortId(), null);
        TestUser user = registerUser("ciclo");

        // resgate
        MvcResult redeemed = redeem(user.token(), promotion)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.usable").value(true))
                .andReturn();
        String code = stringAt(body(redeemed), "$.code");
        assertThat(code).matches("^[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}$");

        // mesma promocao de novo: conflito
        redeem(user.token(), promotion).andExpect(status().isConflict());

        // historico
        mvc.perform(get("/api/users/me/coupons").header(AUTH, bearer(user.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].code").value(code))
                .andExpect(jsonPath("$.content[0].status").value("AVAILABLE"));

        // uso (aceita o codigo em minusculas e com espacos nas pontas)
        useCoupon(user.token(), code.toLowerCase())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("USED"))
                .andExpect(jsonPath("$.usable").value(false))
                .andExpect(jsonPath("$.usedAt").isNotEmpty());

        // segundo uso: regra de negocio (422)
        useCoupon(user.token(), code).andExpect(status().isUnprocessableEntity());

        // histórico filtrado por status
        mvc.perform(get("/api/users/me/coupons").param("status", "USED").header(AUTH, bearer(user.token())))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].usedAt").isNotEmpty());
        mvc.perform(get("/api/users/me/coupons").param("status", "AVAILABLE").header(AUTH, bearer(user.token())))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void redeemShouldStopWhenStockIsGone() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Estoque-" + shortId(), 1);

        redeem(registerUser("a").token(), promotion).andExpect(status().isCreated());
        redeem(registerUser("b").token(), promotion).andExpect(status().isUnprocessableEntity());

        adminGetPromotion(admin, promotion)
                .andExpect(jsonPath("$.remainingRedemptions").value(0))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void couponShouldOnlyBeUsableByItsOwner() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Dono-" + shortId(), null);
        TestUser owner = registerUser("dono");
        TestUser stranger = registerUser("intruso");

        String code = stringAt(body(redeem(owner.token(), promotion).andReturn()), "$.code");

        useCoupon(stranger.token(), code).andExpect(status().isNotFound());
        useCoupon(owner.token(), code).andExpect(status().isOk());
    }

    @Test
    void pausedPromotionShouldBlockCouponUseUntilReactivated() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Pausa-" + shortId(), null);
        TestUser user = registerUser("pausa");
        String code = stringAt(body(redeem(user.token(), promotion).andReturn()), "$.code");

        setPromotionStatus(admin, promotion, "PAUSED").andExpect(status().isOk());
        redeem(registerUser("outro").token(), promotion).andExpect(status().isNotFound());
        useCoupon(user.token(), code).andExpect(status().isUnprocessableEntity());

        setPromotionStatus(admin, promotion, "ACTIVE").andExpect(status().isOk());
        useCoupon(user.token(), code).andExpect(status().isOk());
    }

    @Test
    void promotionWithRedeemedCouponsShouldNotBeDeletable() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Historico-" + shortId(), null);
        redeem(registerUser("hist").token(), promotion).andExpect(status().isCreated());

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/admin/promotions/" + promotion).header(AUTH, bearer(admin)))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------ concorrencia (o ponto mais importante)

    @Test
    void concurrentRedemptionsShouldNeverExceedTheLimit() throws Exception {
        int limit = 3;
        int users = 8;
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "Corrida-" + shortId(), limit);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < users; i++) {
            String token = registerUser("corrida").token();
            tasks.add(() -> redeem(token, promotion).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(Collections.frequency(statuses, 201)).as("resgates aceitos").isEqualTo(limit);
        assertThat(Collections.frequency(statuses, 422)).as("resgates recusados por falta de saldo")
                .isEqualTo(users - limit);
        adminGetPromotion(admin, promotion)
                .andExpect(jsonPath("$.remainingRedemptions").value(0));
    }

    @Test
    void doubleClickRedeemShouldCreateASingleCouponAndKeepTheStockConsistent() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "DuploClique-" + shortId(), 5);
        String token = registerUser("clique").token();

        List<Callable<Integer>> tasks = List.of(
                () -> redeem(token, promotion).andReturn().getResponse().getStatus(),
                () -> redeem(token, promotion).andReturn().getResponse().getStatus());

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        // a tentativa que falhou desfez a propria reserva: sobram 4 de 5
        adminGetPromotion(admin, promotion).andExpect(jsonPath("$.remainingRedemptions").value(4));
    }

    @Test
    void concurrentUseOfTheSameCouponShouldSucceedOnlyOnce() throws Exception {
        String admin = adminToken();
        long promotion = createPromotion(admin, createEstablishment(admin), "UsoDuplo-" + shortId(), null);
        String token = registerUser("usoduplo").token();
        String code = stringAt(body(redeem(token, promotion).andReturn()), "$.code");

        List<Callable<Integer>> tasks = List.of(
                () -> useCoupon(token, code).andReturn().getResponse().getStatus(),
                () -> useCoupon(token, code).andReturn().getResponse().getStatus(),
                () -> useCoupon(token, code).andReturn().getResponse().getStatus());

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(Collections.frequency(statuses, 200)).isEqualTo(1);
        assertThat(Collections.frequency(statuses, 422)).isEqualTo(2);
    }
}
