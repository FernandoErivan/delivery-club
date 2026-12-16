package com.clubedelivery.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordResetTokensTest {

    @Test
    void hashShouldMatchTheOfficialSha256TestVector() {
        assertThat(PasswordResetTokens.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void generatedTokensShouldBeUniqueUrlSafeAndLongEnough() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String token = PasswordResetTokens.generate();
            assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
            tokens.add(token);
        }
        assertThat(tokens).hasSize(2000);
    }

    @Test
    void storedHashShouldNeverEqualTheToken() {
        String token = PasswordResetTokens.generate();

        assertThat(PasswordResetTokens.hash(token)).matches("[0-9a-f]{64}").isNotEqualTo(token);
    }

    @Test
    void maskShouldHideMostOfTheEmail() {
        assertThat(AsyncEmailSender.mask("ana@exemplo.com")).isEqualTo("a***@exemplo.com");
        assertThat(AsyncEmailSender.mask("a@x.com")).isEqualTo("***@x.com");
    }
}
