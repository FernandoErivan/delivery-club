package com.clubedelivery.integration;

import com.clubedelivery.integration.CapturingEmailService.SentEmail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fluxo completo de recuperacao de senha, com PostgreSQL real e a caixa de entrada em memoria.
class PasswordResetIntegrationTest extends IntegrationTestBase {

    private static final Duration WAIT = Duration.ofSeconds(5);

    @Autowired
    private JdbcTemplate jdbc;

    private ResultActions forgot(String email) throws Exception {
        return mvc.perform(post("/api/auth/forgot-password").contentType(JSON).content("""
                {"email":"%s"}
                """.formatted(email)));
    }

    private ResultActions reset(String token, String newPassword) throws Exception {
        return mvc.perform(post("/api/auth/reset-password").contentType(JSON).content("""
                {"token":"%s","newPassword":"%s"}
                """.formatted(token, newPassword)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                {"email":"%s","password":"%s"}
                """.formatted(email, password)));
    }

    @Test
    void completeFlowChangesThePasswordAndEndsEveryOldSession() throws Exception {
        TestUser user = registerUser("esqueci");

        forgot(user.email()).andExpect(status().isAccepted()).andExpect(jsonPath("$.message").isNotEmpty());

        SentEmail email = mailbox.awaitEmails(user.email(), 1, WAIT).get(0);
        assertThat(email.body()).contains(FRONTEND_URL + "/redefinir-senha?token=");
        String token = email.resetToken();

        reset(token, "NovaSenha99").andExpect(status().isOk()).andExpect(jsonPath("$.message").isNotEmpty());

        login(user.email(), "Senha1234").andExpect(status().isUnauthorized());
        String newSession = stringAt(body(login(user.email(), "NovaSenha99").andExpect(status().isOk()).andReturn()),
                "$.accessToken");
        mvc.perform(get("/api/users/me").header(AUTH, bearer(newSession))).andExpect(status().isOk());

        // a sessao aberta ANTES da troca de senha (ex.: de quem tinha o acesso indevido) deixa de valer
        mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token()))).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenCanBeUsedOnlyOnce() throws Exception {
        TestUser user = registerUser("umavez");
        forgot(user.email()).andExpect(status().isAccepted());
        String token = mailbox.awaitEmails(user.email(), 1, WAIT).get(0).resetToken();

        reset(token, "NovaSenha99").andExpect(status().isOk());
        reset(token, "OutraSenha77").andExpect(status().isBadRequest());

        login(user.email(), "NovaSenha99").andExpect(status().isOk());
        login(user.email(), "OutraSenha77").andExpect(status().isUnauthorized());
    }

    @Test
    void anUnknownEmailGetsTheSameAnswerAndNoEmailIsSent() throws Exception {
        String unknown = uniqueEmail("fantasma");

        forgot(unknown).andExpect(status().isAccepted()).andExpect(jsonPath("$.message").isNotEmpty());

        Thread.sleep(700); // o envio, se existisse, aconteceria em segundo plano
        assertThat(mailbox.sentTo(unknown)).isEmpty();
    }

    @Test
    void emailLookupIgnoresCase() throws Exception {
        TestUser user = registerUser("maiuscula");

        forgot(user.email().toUpperCase()).andExpect(status().isAccepted());

        assertThat(mailbox.awaitEmails(user.email(), 1, WAIT)).hasSize(1);
    }

    @Test
    void aNewRequestInvalidatesThePreviousLink() throws Exception {
        TestUser user = registerUser("doislinks");

        forgot(user.email()).andExpect(status().isAccepted());
        String first = mailbox.awaitEmails(user.email(), 1, WAIT).get(0).resetToken();
        forgot(user.email()).andExpect(status().isAccepted());
        String second = mailbox.awaitEmails(user.email(), 2, WAIT).get(1).resetToken();
        assertThat(second).isNotEqualTo(first);

        reset(first, "NovaSenha99").andExpect(status().isBadRequest());
        reset(second, "NovaSenha99").andExpect(status().isOk());
    }

    @Test
    void requestsAreLimitedToThreePerHourForEachAccount() throws Exception {
        TestUser user = registerUser("limite");

        for (int i = 0; i < 5; i++) {
            forgot(user.email()).andExpect(status().isAccepted()); // a resposta nao muda: nao revela o limite
        }

        mailbox.awaitEmails(user.email(), 3, WAIT);
        Thread.sleep(700);
        assertThat(mailbox.sentTo(user.email())).hasSize(3);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        TestUser user = registerUser("expirado");
        forgot(user.email()).andExpect(status().isAccepted());
        String token = mailbox.awaitEmails(user.email(), 1, WAIT).get(0).resetToken();

        jdbc.update("update password_reset_tokens set expires_at = now() - interval '1 minute' "
                + "where user_id = (select id from users where email = ?)", user.email());

        reset(token, "NovaSenha99").andExpect(status().isBadRequest());
        login(user.email(), "Senha1234").andExpect(status().isOk()); // a senha antiga continua valendo
    }

    @Test
    void invalidTokensAndWeakPasswordsAreRejected() throws Exception {
        reset("token-que-nao-existe", "NovaSenha99")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Link de redefinição inválido ou expirado. Solicite um novo."));

        TestUser user = registerUser("fraca");
        forgot(user.email()).andExpect(status().isAccepted());
        String token = mailbox.awaitEmails(user.email(), 1, WAIT).get(0).resetToken();

        reset(token, "curta").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.newPassword").exists());
        reset(token, "somenteletras").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.newPassword").exists());

        // uma senha recusada NAO consome o link
        reset(token, "NovaSenha99").andExpect(status().isOk());
    }

    @Test
    void forgotPasswordRejectsMalformedEmails() throws Exception {
        forgot("isto-nao-e-um-email").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.email").exists());
        mvc.perform(post("/api/auth/forgot-password").contentType(JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theEndpointsArePublic() throws Exception {
        forgot(uniqueEmail("publico")).andExpect(status().isAccepted());
        reset("qualquer", "NovaSenha99").andExpect(status().isBadRequest()); // 400 (e nao 401): nao exige login
    }
}
