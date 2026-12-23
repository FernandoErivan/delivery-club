package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Matriz de permissões: publico x usuario logado x ADMIN.
class SecurityIntegrationTest extends IntegrationTestBase {

    private static final String NEW_ESTABLISHMENT = """
            {"name":"Lanchonete Seguranca","category":"Lanches"}
            """;

    @Test
    void publicReadsShouldNotRequireLogin() throws Exception {
        mvc.perform(get("/api/establishments")).andExpect(status().isOk());
        mvc.perform(get("/api/promotions")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void writingEstablishmentsShouldRequireAdmin() throws Exception {
        TestUser user = registerUser("comum");

        mvc.perform(post("/api/establishments").contentType(JSON).content(NEW_ESTABLISHMENT))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/establishments").header(AUTH, bearer(user.token()))
                        .contentType(JSON).content(NEW_ESTABLISHMENT))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/establishments").header(AUTH, bearer(adminToken()))
                        .contentType(JSON).content(NEW_ESTABLISHMENT))
                .andExpect(status().isCreated());
    }

    @Test
    void adminAreaShouldBeForbiddenForRegularUsers() throws Exception {
        TestUser user = registerUser("comum");

        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/dashboard").header(AUTH, bearer(user.token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/promotions").header(AUTH, bearer(user.token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/dashboard").header(AUTH, bearer(adminToken())))
                .andExpect(status().isOk());
    }

    @Test
    void couponEndpointsShouldRequireLogin() throws Exception {
        mvc.perform(post("/api/coupons/redeem/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me/coupons")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/coupons/ABCDE-FGHJK/use")).andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedOrGarbageTokensShouldBeRejected() throws Exception {
        String token = registerUser("token").token();
        String tampered = token.substring(0, token.length() - 3) + "abc";

        mvc.perform(get("/api/users/me").header(AUTH, bearer(tampered))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header(AUTH, bearer("isto-nao-e-um-jwt"))).andExpect(status().isUnauthorized());
    }
}
