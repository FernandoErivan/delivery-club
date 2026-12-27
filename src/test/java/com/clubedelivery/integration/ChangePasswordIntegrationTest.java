package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Troca de senha com o usuario logado (PUT /api/users/me/password), com PostgreSQL real.
class ChangePasswordIntegrationTest extends IntegrationTestBase {

    private static final String OLD_PASSWORD = "Senha1234"; // a senha que registerUser() cadastra
    private static final String NEW_PASSWORD = "NovaSenha99";

    private ResultActions change(String token, String currentPassword, String newPassword) throws Exception {
        return mvc.perform(put("/api/users/me/password").header(AUTH, bearer(token)).contentType(JSON).content("""
                {"currentPassword":"%s","newPassword":"%s"}
                """.formatted(currentPassword, newPassword)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                {"email":"%s","password":"%s"}
                """.formatted(email, password)));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/users/me").header(AUTH, bearer(token)));
    }

    @Test
    void changingThePasswordKeepsTheCurrentSessionAndEndsAllTheOthers() throws Exception {
        TestUser user = registerUser("troca");
        String otherDevice = stringAt(body(login(user.email(), OLD_PASSWORD).andExpect(status().isOk()).andReturn()),
                "$.accessToken");

        MvcResult changed = change(user.token(), OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isOk()).andReturn();
        String newToken = stringAt(body(changed), "$.accessToken");
        assertThat(stringAt(body(changed), "$.tokenType")).isEqualTo("Bearer");
        assertThat(stringAt(body(changed), "$.user.email")).isEqualTo(user.email());

        // a sessao que fez a troca continua logada, com o token novo...
        me(newToken).andExpect(status().isOk());
        // ...e os tokens antigos (o dela e o de outro aparelho) deixam de valer
        me(user.token()).andExpect(status().isUnauthorized());
        me(otherDevice).andExpect(status().isUnauthorized());

        login(user.email(), OLD_PASSWORD).andExpect(status().isUnauthorized());
        login(user.email(), NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void wrongCurrentPasswordIsRejectedOnItsFieldAndDoesNotEndTheSession() throws Exception {
        TestUser user = registerUser("atualerrada");

        // 422 (e nao 401): o front trata 401 como sessao expirada e deslogaria a pessoa
        change(user.token(), "SenhaErrada77", NEW_PASSWORD)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields.currentPassword").isNotEmpty());

        me(user.token()).andExpect(status().isOk());
        login(user.email(), OLD_PASSWORD).andExpect(status().isOk());
        login(user.email(), NEW_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void newPasswordEqualToTheCurrentOneIsRejectedOnItsField() throws Exception {
        TestUser user = registerUser("igual");

        change(user.token(), OLD_PASSWORD, OLD_PASSWORD)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields.newPassword").isNotEmpty());

        me(user.token()).andExpect(status().isOk());
    }

    @Test
    void invalidRequestsReturnFieldErrors() throws Exception {
        TestUser user = registerUser("invalida");

        // nova senha fraca (curta e sem numero)
        change(user.token(), OLD_PASSWORD, "abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").isNotEmpty());

        // faltou a senha atual
        mvc.perform(put("/api/users/me/password").header(AUTH, bearer(user.token())).contentType(JSON)
                        .content("{\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.currentPassword").isNotEmpty());

        me(user.token()).andExpect(status().isOk());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(put("/api/users/me/password").contentType(JSON).content("""
                {"currentPassword":"%s","newPassword":"%s"}
                """.formatted(OLD_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());

        change("token-que-nao-existe", OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetLinksRequestedBeforeTheChangeStopWorking() throws Exception {
        TestUser user = registerUser("linkpendente");
        mvc.perform(post("/api/auth/forgot-password").contentType(JSON).content("""
                {"email":"%s"}
                """.formatted(user.email()))).andExpect(status().isAccepted());
        String resetToken = mailbox.awaitEmails(user.email(), 1, Duration.ofSeconds(5)).get(0).resetToken();

        change(user.token(), OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        // o link que estava na caixa de entrada nao pode mais trocar a senha
        mvc.perform(post("/api/auth/reset-password").contentType(JSON).content("""
                {"token":"%s","newPassword":"OutraSenha77"}
                """.formatted(resetToken))).andExpect(status().isBadRequest());

        login(user.email(), NEW_PASSWORD).andExpect(status().isOk());
        login(user.email(), "OutraSenha77").andExpect(status().isUnauthorized());
    }
}
