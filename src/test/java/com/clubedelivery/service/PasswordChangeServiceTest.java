package com.clubedelivery.service;

import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.ChangePasswordRequest;
import com.clubedelivery.exception.FieldBusinessException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.PasswordResetTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordChangeServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T12:00:00Z");
    private static final String EMAIL = "ana@exemplo.com";

    @Mock
    private UserService userService;

    @Mock
    private AuthService authService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordResetTokenRepository resetTokens;

    private PasswordChangeService service;

    @BeforeEach
    void setUp() {
        service = new PasswordChangeService(userService, authService, passwordEncoder, resetTokens,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static User user() {
        User u = new User();
        u.setId(7L);
        u.setEmail(EMAIL);
        u.setPasswordHash("hash-atual");
        return u;
    }

    @Test
    void shouldChangeThePasswordEndOldResetLinksAndReturnANewSession() {
        User user = user();
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("SenhaAtual1", "hash-atual")).thenReturn(true);
        when(passwordEncoder.matches("NovaSenha99", "hash-atual")).thenReturn(false);
        AuthResponse session = new AuthResponse("token-novo", "Bearer", 7200, null);
        when(authService.buildResponse(user)).thenReturn(session);

        AuthResponse result = service.changePassword(EMAIL, new ChangePasswordRequest("SenhaAtual1", "NovaSenha99"));

        assertThat(result).isSameAs(session);
        verify(userService).changePassword(user, "NovaSenha99");
        verify(resetTokens).invalidateActiveTokens(7L, NOW);
    }

    @Test
    void wrongCurrentPasswordShouldBeRejectedOnTheCurrentPasswordFieldAndChangeNothing() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("errada123", "hash-atual")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(EMAIL, new ChangePasswordRequest("errada123", "NovaSenha99")))
                .isInstanceOfSatisfying(FieldBusinessException.class, ex -> {
                    assertThat(ex.getField()).isEqualTo("currentPassword");
                    assertThat(ex.getMessage()).isEqualTo("A senha atual está incorreta");
                });

        verify(userService, never()).changePassword(any(User.class), any(String.class));
        verifyNoInteractions(resetTokens, authService);
    }

    @Test
    void newPasswordEqualToTheCurrentOneShouldBeRejectedOnTheNewPasswordField() {
        when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("Senha1234", "hash-atual")).thenReturn(true); // vale para as duas conferencias

        assertThatThrownBy(() -> service.changePassword(EMAIL, new ChangePasswordRequest("Senha1234", "Senha1234")))
                .isInstanceOfSatisfying(FieldBusinessException.class, ex -> {
                    assertThat(ex.getField()).isEqualTo("newPassword");
                    assertThat(ex.getMessage()).isEqualTo("A nova senha deve ser diferente da atual");
                });

        verify(userService, never()).changePassword(any(User.class), any(String.class));
        verifyNoInteractions(resetTokens, authService);
    }

    @Test
    void unknownUserShouldBeNotFound() {
        when(userService.findByEmail("sumiu@exemplo.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changePassword("sumiu@exemplo.com",
                new ChangePasswordRequest("SenhaAtual1", "NovaSenha99")))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(passwordEncoder, resetTokens, authService);
    }
}
