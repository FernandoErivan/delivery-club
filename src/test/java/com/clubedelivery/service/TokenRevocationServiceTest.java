package com.clubedelivery.service;

import com.clubedelivery.model.RevokedToken;
import com.clubedelivery.repository.RevokedTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenRevocationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");
    private static final Instant EXPIRES = NOW.plus(Duration.ofMinutes(90));

    @Mock
    private RevokedTokenRepository repository;

    private TokenRevocationService service;

    @BeforeEach
    void setUp() {
        service = new TokenRevocationService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldStoreTheTokenIdUntilItExpiresAndCleanOldEntries() {
        when(repository.existsById("jti-1")).thenReturn(false);

        service.revoke("jti-1", EXPIRES);

        verify(repository).deleteExpired(NOW);
        ArgumentCaptor<RevokedToken> saved = ArgumentCaptor.forClass(RevokedToken.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getJti()).isEqualTo("jti-1");
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(EXPIRES);
        assertThat(saved.getValue().getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void shouldNotStoreTheSameTokenTwice() {
        when(repository.existsById("jti-1")).thenReturn(true);

        service.revoke("jti-1", EXPIRES);

        verify(repository, never()).save(any(RevokedToken.class));
    }

    @Test
    void shouldIgnoreLegacyTokensWithoutId() {
        service.revoke(null, EXPIRES);
        service.revoke("  ", EXPIRES);

        verify(repository, never()).save(any(RevokedToken.class));
    }

    @Test
    void shouldSwallowTheDuplicateInsertOfSimultaneousLogouts() {
        when(repository.existsById("jti-1")).thenReturn(false);
        when(repository.save(any(RevokedToken.class))).thenThrow(new DataIntegrityViolationException("pk"));

        assertThatCode(() -> service.revoke("jti-1", EXPIRES)).doesNotThrowAnyException();
    }
}
