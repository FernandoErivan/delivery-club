package com.clubedelivery.service;

import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.LoginRequest;
import com.clubedelivery.dto.RegisterRequest;
import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import com.clubedelivery.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userService, passwordEncoder, jwtService);
    }

    private static User user() {
        User u = new User();
        u.setId(1L);
        u.setName("Ana");
        u.setEmail("ana@exemplo.com");
        u.setPasswordHash("hash");
        u.setRole(Role.USER);
        return u;
    }

    @Test
    void registerShouldAlwaysCreateRegularUserAndReturnToken() {
        User u = user();
        RegisterRequest request = new RegisterRequest("Ana", "ana@exemplo.com", "81999990000", "Senha1234");
        when(userService.create("Ana", "ana@exemplo.com", "81999990000", "Senha1234", Role.USER)).thenReturn(u);
        when(jwtService.generateToken(u)).thenReturn("token-123");
        when(jwtService.getExpirationSeconds()).thenReturn(7200L);

        AuthResponse response = authService.register(request);

        assertThat(response.accessToken()).isEqualTo("token-123");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(7200L);
        assertThat(response.user().email()).isEqualTo("ana@exemplo.com");
        assertThat(response.user().role()).isEqualTo(Role.USER);
    }

    @Test
    void loginShouldReturnTokenWhenCredentialsMatch() {
        User u = user();
        when(userService.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Senha1234", "hash")).thenReturn(true);
        when(jwtService.generateToken(u)).thenReturn("token-123");
        when(jwtService.getExpirationSeconds()).thenReturn(7200L);

        AuthResponse response = authService.login(new LoginRequest("ana@exemplo.com", "Senha1234"));

        assertThat(response.accessToken()).isEqualTo("token-123");
    }

    @Test
    void loginShouldFailWithWrongPassword() {
        when(userService.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@exemplo.com", "errada")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginShouldFailForUnknownEmailWithSameError() {
        when(userService.findByEmail("naoexiste@exemplo.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("naoexiste@exemplo.com", "qualquer1")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }
}
