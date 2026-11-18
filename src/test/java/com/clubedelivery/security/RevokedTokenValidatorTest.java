package com.clubedelivery.security;

import com.clubedelivery.repository.RevokedTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevokedTokenValidatorTest {

    @Mock
    private RevokedTokenRepository repository;

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("valor-do-token")
                .header("alg", "HS256")
                .subject("ana@exemplo.com")
                .issuedAt(Instant.parse("2026-11-10T12:00:00Z"))
                .expiresAt(Instant.parse("2026-11-10T14:00:00Z"));
    }

    @Test
    void shouldRejectRevokedToken() {
        when(repository.existsById("jti-revogado")).thenReturn(true);

        var result = new RevokedTokenValidator(repository).validate(token().jti("jti-revogado").build());

        assertThat(result.hasErrors()).isTrue();
    }

    @Test
    void shouldAcceptTokenThatWasNotRevoked() {
        when(repository.existsById("jti-ativo")).thenReturn(false);

        var result = new RevokedTokenValidator(repository).validate(token().jti("jti-ativo").build());

        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void shouldAcceptLegacyTokenWithoutId() {
        var result = new RevokedTokenValidator(repository).validate(token().build());

        assertThat(result.hasErrors()).isFalse();
    }
}
