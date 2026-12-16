package com.clubedelivery.service;

import com.clubedelivery.dto.UpdateProfileRequest;
import com.clubedelivery.dto.UserResponse;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User create(String name, String email, String phone, String rawPassword, Role role) {
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        User user = new User();
        user.setName(name.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizePhone(phone));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public UserResponse getMe(String email) {
        return UserResponse.from(getByEmailOrThrow(email));
    }

    @Transactional
    public UserResponse updateMe(String email, UpdateProfileRequest request) {
        User user = getByEmailOrThrow(email);
        user.setName(request.name().trim());
        user.setPhone(normalizePhone(request.phone()));
        return UserResponse.from(user); // entidade gerenciada: flush no commit
    }

     // Troca a senha (BCrypt) e sobe a versao da senha, o que invalida TODOS os tokens JWT emitidos antes.
     // Deve ser chamado dentro de transacao com um usuario gerenciado.
    public void changePassword(User user, String rawPassword) {
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setPasswordVersion(user.getPasswordVersion() + 1);
    }

    private User getByEmailOrThrow(String email) {
        return userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }
}
