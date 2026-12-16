package com.clubedelivery.service;

import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void createShouldNormalizeFieldsAndHashPassword() {
        when(userRepository.existsByEmail("ana@exemplo.com")).thenReturn(false);
        when(passwordEncoder.encode("Senha1234")).thenReturn("HASH");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User created = userService.create("  Ana Souza ", "  ANA@Exemplo.com ",
                "(81) 99999-0000", "Senha1234", Role.USER);

        assertThat(created.getName()).isEqualTo("Ana Souza");
        assertThat(created.getEmail()).isEqualTo("ana@exemplo.com");
        assertThat(created.getPhone()).isEqualTo("81999990000");
        assertThat(created.getPasswordHash()).isEqualTo("HASH");
        assertThat(created.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void createShouldRejectDuplicatedEmail() {
        when(userRepository.existsByEmail("ana@exemplo.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.create("Ana", "ana@exemplo.com",
                "81999990000", "Senha1234", Role.USER))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void changePasswordShouldHashTheNewPasswordAndBumpTheVersion() {
        User user = new User();
        user.setPasswordHash("antigo");
        user.setPasswordVersion(2);
        when(passwordEncoder.encode("NovaSenha99")).thenReturn("NOVO-HASH");

        userService.changePassword(user, "NovaSenha99");

        assertThat(user.getPasswordHash()).isEqualTo("NOVO-HASH");
        assertThat(user.getPasswordVersion()).isEqualTo(3);
    }
}
