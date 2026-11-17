package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// O navegador só deixa o front chamar a API se estes cabecalhos vierem corretos.
class CorsIntegrationTest extends IntegrationTestBase {

    private static final String FORBIDDEN_ORIGIN = "https://site-malicioso.test";

    @Test
    void preflightFromAllowedOriginShouldBeAccepted() throws Exception {
        String allowedMethods = mvc.perform(options("/api/coupons/redeem/1")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andReturn().getResponse().getHeader("Access-Control-Allow-Methods");

        assertThat(allowedMethods).contains("POST");
    }

    @Test
    void preflightShouldAllowPatchAndDeleteUsedByTheAdminArea() throws Exception {
        for (String method : new String[]{"PATCH", "PUT", "DELETE"}) {
            mvc.perform(options("/api/admin/promotions/1/status")
                            .header("Origin", ALLOWED_ORIGIN)
                            .header("Access-Control-Request-Method", method)
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void preflightFromUnknownOriginShouldBeRejected() throws Exception {
        mvc.perform(options("/api/promotions")
                        .header("Origin", FORBIDDEN_ORIGIN)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void actualRequestFromAllowedOriginShouldCarryTheCorsHeader() throws Exception {
        mvc.perform(get("/api/promotions").header("Origin", ALLOWED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    @Test
    void unauthorizedResponsesShouldAlsoCarryTheCorsHeaderSoTheFrontCanReadThe401() throws Exception {
        mvc.perform(get("/api/users/me").header("Origin", ALLOWED_ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    @Test
    void requestsFromUnknownOriginShouldNotReceiveTheCorsHeader() throws Exception {
        mvc.perform(get("/api/promotions").header("Origin", FORBIDDEN_ORIGIN))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
