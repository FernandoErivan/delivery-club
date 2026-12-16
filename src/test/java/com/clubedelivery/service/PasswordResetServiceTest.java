package com.clubedelivery.service;

import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.model.PasswordResetToken;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.PasswordResetTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");

    @Mock
    private PasswordResetTokenRepository tokens;

    @Mock
    private UserService userService;

    @Mock
    private AsyncEmailSender emailSender;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        // a barra final da URL do front e removida ao montar o link
        service = new PasswordResetService(tokens, userService, emailSender,
                Clock.fixed(NOW, ZoneOffset.UTC), 30, "https://front.test/");
    }

    private static User user() {
        User u = new User();
        u.setId(7L);
        u.setName("Ana");
        u.setEmail("ana@exemplo.com");
        return u;
    }

    // ------------------------------------------------------------ pedido de redefinicao

    @Test
    void unknownEmailShouldDoNothingAndRevealNothing() {
        when(userService.findByEmail("naoexiste@exemplo.com")).thenReturn(Optional.empty());

        service.requestReset("naoexiste@exemplo.com");

        verify(tokens, never()).save(any(PasswordResetToken.class));
        verifyNoInteractions(emailSender);
    }

    @Test
    void knownEmailShouldStoreOnlyTheHashAndEmailTheLink() {
        when(userService.findByEmail("Ana@Exemplo.com")).thenReturn(Optional.of(user()));
        when(tokens.countByUserIdAndCreatedAtAfter(7L, NOW.minus(1, ChronoUnit.HOURS))).thenReturn(0L);

        service.requestReset("Ana@Exemplo.com");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokens).save(saved.capture());
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendAsync(eq("ana@exemplo.com"), eq("Ana"), anyString(), body.capture());

        assertThat(body.getValue()).contains("https://front.test/redefinir-senha?token=");
        Matcher link = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        assertThat(link.find()).isTrue();
        String rawToken = link.group(1);

        assertThat(saved.getValue().getTokenHash()).isEqualTo(PasswordResetTokens.hash(rawToken)).isNotEqualTo(rawToken);
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(30, ChronoUnit.MINUTES));
        assertThat(saved.getValue().getUser().getId()).isEqualTo(7L);
        verify(tokens).invalidateActiveTokens(7L, NOW); // o novo link substitui os anteriores
    }

    @Test
    void shouldStopAfterThreeRequestsPerHour() {
        when(userService.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(user()));
        when(tokens.countByUserIdAndCreatedAtAfter(7L, NOW.minus(1, ChronoUnit.HOURS))).thenReturn(3L);

        service.requestReset("ana@exemplo.com");

        verify(tokens, never()).save(any(PasswordResetToken.class));
        verifyNoInteractions(emailSender);
    }

    // ------------------------------------------------------------ uso do token

    @Test
    void validTokenShouldChangeThePasswordAndKillOtherLinks() {
        User user = user();
        PasswordResetToken token = new PasswordResetToken();
        token.setId(5L);
        token.setUser(user);
        when(tokens.findByTokenHash(PasswordResetTokens.hash("token-original"))).thenReturn(Optional.of(token));
        when(tokens.markUsed(5L, NOW)).thenReturn(1);

        service.resetPassword("  token-original ", "NovaSenha99");

        verify(userService).changePassword(user, "NovaSenha99");
        verify(tokens).invalidateActiveTokens(7L, NOW);
    }

    @Test
    void unknownTokenShouldBeRejectedWithTheGenericMessage() {
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetPassword("qualquer", "NovaSenha99"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(PasswordResetService.INVALID_LINK_MESSAGE);
        verify(tokens, never()).markUsed(any(), any());
    }

    @Test
    void usedOrExpiredOrRacedTokenShouldBeRejectedAndLeaveThePasswordAlone() {
        PasswordResetToken token = new PasswordResetToken();
        token.setId(5L);
        token.setUser(user());
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(token));
        when(tokens.markUsed(5L, NOW)).thenReturn(0); // ja usado, expirado ou consumido por outra requisicao

        assertThatThrownBy(() -> service.resetPassword("token", "NovaSenha99"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(PasswordResetService.INVALID_LINK_MESSAGE);
        verify(userService, never()).changePassword(any(User.class), anyString());
    }
}
