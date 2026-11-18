package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Logout de verdade: o token deixa de valer no servidor, e não apenas no navegador.
class LogoutIntegrationTest extends IntegrationTestBase {

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"%s","password":"Senha1234"}
                        """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return stringAt(body(result), "$.accessToken");
    }

    @Test
    void logoutShouldRevokeTheTokenImmediately() throws Exception {
        TestUser user = registerUser("logout");

        mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token()))).andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout").header(AUTH, bearer(user.token())))
                .andExpect(status().isNoContent());

        // o MESMO token, ainda dentro do prazo de validade, agora e recusado
        mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header(AUTH, bearer(user.token())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutShouldOnlyEndTheSessionThatMadeTheRequest() throws Exception {
        TestUser user = registerUser("duassessoes");
        String otherSession = login(user.email());
        assertThat(otherSession).isNotEqualTo(user.token());

        mvc.perform(post("/api/auth/logout").header(AUTH, bearer(user.token())))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token()))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header(AUTH, bearer(otherSession))).andExpect(status().isOk());
    }

    @Test
    void userShouldBeAbleToLoginAgainAfterLogout() throws Exception {
        TestUser user = registerUser("relogin");
        mvc.perform(post("/api/auth/logout").header(AUTH, bearer(user.token()))).andExpect(status().isNoContent());

        String fresh = login(user.email());

        mvc.perform(get("/api/users/me").header(AUTH, bearer(fresh))).andExpect(status().isOk());
    }

    @Test
    void logoutShouldRequireAToken() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header(AUTH, bearer("isto-nao-e-um-jwt")))
                .andExpect(status().isUnauthorized());
    }
}
