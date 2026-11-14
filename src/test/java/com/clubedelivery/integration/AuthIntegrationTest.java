package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void registerShouldCreateRegularUserAndNeverExposePassword() throws Exception {
        String email = uniqueEmail("novo");

        mvc.perform(post("/api/auth/register").contentType(JSON).content(registerBody(email, "Senha1234")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.password").doesNotExist());
    }

    @Test
    void registerShouldIgnoreRoleSentByTheClient() throws Exception {
        String email = uniqueEmail("tentativa");

        mvc.perform(post("/api/auth/register").contentType(JSON).content("""
                        {"name":"Hacker","email":"%s","phone":"(81) 99999-0000",
                         "password":"Senha1234","role":"ADMIN"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    void registerShouldRejectDuplicatedEmailEvenWithDifferentCase() throws Exception {
        String email = uniqueEmail("duplicado");
        mvc.perform(post("/api/auth/register").contentType(JSON).content(registerBody(email, "Senha1234")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/register").contentType(JSON)
                        .content(registerBody(email.toUpperCase(), "Senha1234")))
                .andExpect(status().isConflict());
    }

    @Test
    void registerShouldReturnFieldErrorsForInvalidData() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(JSON).content("""
                        {"name":"","email":"invalido","phone":"1","password":"123"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists())
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.phone").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void loginShouldWorkWithAnyEmailCase() throws Exception {
        String email = uniqueEmail("login");
        mvc.perform(post("/api/auth/register").contentType(JSON).content(registerBody(email, "Senha1234")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"%s","password":"Senha1234"}
                        """.formatted(email.toUpperCase())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void loginShouldGiveTheSameGenericErrorForWrongPasswordAndUnknownEmail() throws Exception {
        String email = uniqueEmail("erro");
        mvc.perform(post("/api/auth/register").contentType(JSON).content(registerBody(email, "Senha1234")))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"%s","password":"SenhaErrada1"}
                        """.formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciais inválidas"));

        mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"naoexiste-%s@teste.com","password":"Senha1234"}
                        """.formatted(shortId())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciais inválidas"));
    }

    @Test
    void seededAdminShouldLoginWithAdminRole() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(ADMIN_EMAIL, ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void profileShouldRequireTokenAndAllowUpdatingNameAndPhone() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());

        TestUser user = registerUser("perfil");

        mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(user.email()));

        mvc.perform(put("/api/users/me").header(AUTH, bearer(user.token())).contentType(JSON).content("""
                        {"name":"Nome Atualizado","phone":"(81) 98888-7777"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nome Atualizado"))
                .andExpect(jsonPath("$.phone").value("81988887777"));

        MvcResult me = mvc.perform(get("/api/users/me").header(AUTH, bearer(user.token())))
                .andExpect(status().isOk()).andReturn();
        org.assertj.core.api.Assertions.assertThat(stringAt(body(me), "$.name")).isEqualTo("Nome Atualizado");
    }
}
