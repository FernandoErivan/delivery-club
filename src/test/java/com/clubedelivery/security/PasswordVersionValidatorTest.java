package com.clubedelivery.security;

import com.clubedelivery.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordVersionValidatorTest {

    @Mock
    private UserRepository users;

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("valor-do-token")
                .header("alg", "HS256")
                .subject("ana@exemplo.com")
                .issuedAt(Instant.parse("2026-11-10T12:00:00Z"))
                .expiresAt(Instant.parse("2026-11-10T14:00:00Z"));
    }

    @Test
    void shouldAcceptTokenFromTheCurrentPasswordVersion() {
        when(users.findPasswordVersionByEmail("ana@exemplo.com")).thenReturn(Optional.of(2));

        assertThat(new PasswordVersionValidator(users).validate(token().claim("pv", 2).build()).hasErrors()).isFalse();
    }

    @Test
    void shouldRejectTokenIssuedBeforeThePasswordWasChanged() {
        when(users.findPasswordVersionByEmail("ana@exemplo.com")).thenReturn(Optional.of(3));

        assertThat(new PasswordVersionValidator(users).validate(token().claim("pv", 2).build()).hasErrors()).isTrue();
    }

    @Test
    void legacyTokenWithoutTheClaimCountsAsVersionZero() {
        when(users.findPasswordVersionByEmail("ana@exemplo.com")).thenReturn(Optional.of(0));
        assertThat(new PasswordVersionValidator(users).validate(token().build()).hasErrors()).isFalse();
    }

    @Test
    void legacyTokenShouldBeRejectedOnceThePasswordWasChanged() {
        when(users.findPasswordVersionByEmail("ana@exemplo.com")).thenReturn(Optional.of(1));

        assertThat(new PasswordVersionValidator(users).validate(token().build()).hasErrors()).isTrue();
    }

    @Test
    void shouldRejectTokenOfAnAccountThatNoLongerExists() {
        when(users.findPasswordVersionByEmail("ana@exemplo.com")).thenReturn(Optional.empty());

        assertThat(new PasswordVersionValidator(users).validate(token().claim("pv", 0).build()).hasErrors()).isTrue();
    }
}
