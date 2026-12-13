package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardIntegrationTest extends IntegrationTestBase {

    private String dashboard(String adminToken) throws Exception {
        MvcResult result = mvc.perform(get("/api/admin/dashboard").param("top", "20")
                        .header(AUTH, bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        return body(result);
    }

    @Test
    void dashboardShouldReflectUsersPromotionsCouponsAndRanking() throws Exception {
        String admin = adminToken();
        String before = dashboard(admin);

        long establishment = createEstablishment(admin);
        String title = "Ranking-" + shortId();
        long promotion = createPromotion(admin, establishment, title, null);
        TestUser user = registerUser("dash");
        String code = stringAt(body(redeem(user.token(), promotion).andReturn()), "$.code");
        useCoupon(user.token(), code).andExpect(status().isOk());

        String after = dashboard(admin);

        assertThat(longAt(after, "$.totalUsers")).isEqualTo(longAt(before, "$.totalUsers") + 1);
        assertThat(longAt(after, "$.totalEstablishments")).isEqualTo(longAt(before, "$.totalEstablishments") + 1);
        assertThat(longAt(after, "$.activePromotions")).isEqualTo(longAt(before, "$.activePromotions") + 1);
        assertThat(longAt(after, "$.couponsRedeemed")).isEqualTo(longAt(before, "$.couponsRedeemed") + 1);
        assertThat(longAt(after, "$.couponsUsed")).isEqualTo(longAt(before, "$.couponsUsed") + 1);

        Number rate = com.jayway.jsonpath.JsonPath.read(after, "$.conversionRatePercent");
        assertThat(rate.doubleValue()).isBetween(0.0, 100.0);

        List<Number> redemptions = com.jayway.jsonpath.JsonPath.read(after,
                "$.topPromotions[?(@.title=='" + title + "')].redemptions");
        List<Number> usages = com.jayway.jsonpath.JsonPath.read(after,
                "$.topPromotions[?(@.title=='" + title + "')].usages");
        assertThat(redemptions).hasSize(1);
        assertThat(redemptions.get(0).longValue()).isEqualTo(1L);
        assertThat(usages.get(0).longValue()).isEqualTo(1L);
    }

    @Test
    void dashboardShouldRejectInvalidTop() throws Exception {
        String admin = adminToken();
        mvc.perform(get("/api/admin/dashboard").param("top", "0").header(AUTH, bearer(admin)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/dashboard").param("top", "21").header(AUTH, bearer(admin)))
                .andExpect(status().isBadRequest());
    }
}
