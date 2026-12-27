package com.clubedelivery.service;

import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.ChangePasswordRequest;
import com.clubedelivery.exception.FieldBusinessException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

// Troca de senha com o usuario logado (ele sabe a senha atual). Para esquecimento de senha, veja PasswordResetService.
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

    private final UserService userService;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenRepository resetTokens;
    private final Clock clock;

    /**
     * Confere a senha atual, grava a nova e sobe a versao da senha: TODOS os tokens emitidos antes (inclusive o
     * usado nesta chamada) deixam de valer. Por isso devolve um token NOVO, para a sessao atual continuar logada.
     *
     * <p>Erros de regra viram 422 com o campo em "fields" (nunca 401, que o front trataria como sessao expirada).
     */
    @Transactional
    public AuthResponse changePassword(String email, ChangePasswordRequest request) {
        User user = userService.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new FieldBusinessException("currentPassword", "A senha atual está incorreta");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new FieldBusinessException("newPassword", "A nova senha deve ser diferente da atual");
        }

        userService.changePassword(user, request.newPassword()); // hash novo + versao da senha + 1
        // Links de "esqueci minha senha" ainda ativos perdem a validade, como na redefinicao por e-mail.
        resetTokens.invalidateActiveTokens(user.getId(), Instant.now(clock));

        return authService.buildResponse(user); // token novo, ja com a versao nova da senha
    }
}
