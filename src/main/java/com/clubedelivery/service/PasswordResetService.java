package com.clubedelivery.service;

import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.model.PasswordResetToken;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.PasswordResetTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

// Recuperacao de senha:
//  1) o usuario informa o e-mail; se a conta existir, recebe um link de uso unico e com prazo;
// 2) pelo link, informa a nova senha; o token e consumido e TODAS as sessoes antigas deixam de valer.
// A resposta do passo 1 e sempre a mesma, exista a conta ou nao.
@Slf4j
@Service
public class PasswordResetService {

    static final int MAX_REQUESTS_PER_HOUR = 3;
    static final String INVALID_LINK_MESSAGE = "Link de redefinição inválido ou expirado. Solicite um novo.";

    private final PasswordResetTokenRepository tokens;
    private final UserService userService;
    private final AsyncEmailSender emailSender;
    private final Clock clock;
    private final long expirationMinutes;
    private final String frontendUrl;

    public PasswordResetService(PasswordResetTokenRepository tokens,
                                UserService userService,
                                AsyncEmailSender emailSender,
                                Clock clock,
                                @Value("${app.password-reset.expiration-minutes}") long expirationMinutes,
                                @Value("${app.frontend-url}") String frontendUrl) {
        this.tokens = tokens;
        this.userService = userService;
        this.emailSender = emailSender;
        this.clock = clock;
        this.expirationMinutes = expirationMinutes;
        this.frontendUrl = frontendUrl.trim().replaceAll("/+$", "");
    }

    @Transactional
    public void requestReset(String rawEmail) {
        Instant now = Instant.now(clock);
        tokens.deleteOlderThan(now.minus(1, ChronoUnit.DAYS));

        Optional<User> found = userService.findByEmail(rawEmail);
        if (found.isEmpty()) {
            return; // mesma resposta de quando a conta existe: nao revela quais e-mails estao cadastrados
        }
        User user = found.get();

        if (tokens.countByUserIdAndCreatedAtAfter(user.getId(), now.minus(1, ChronoUnit.HOURS)) >= MAX_REQUESTS_PER_HOUR) {
            log.warn("Limite de pedidos de redefinição atingido para o usuário {}", user.getId());
            return; // evita usar o sistema para inundar a caixa de entrada de alguem
        }

        tokens.invalidateActiveTokens(user.getId(), now); // o novo link substitui os anteriores

        String rawToken = PasswordResetTokens.generate();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(PasswordResetTokens.hash(rawToken));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(expirationMinutes, ChronoUnit.MINUTES));
        tokens.save(token);

        String link = frontendUrl + "/redefinir-senha?token=" + rawToken;
        String body = buildEmailBody(user.getName(), link);
        // So envia depois do commit: o link nunca chega a alguem antes de o token existir no banco
        afterCommit(() -> emailSender.sendAsync(
                user.getEmail(), user.getName(), "Redefinição de senha — Clube Delivery", body));
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        Instant now = Instant.now(clock);

        PasswordResetToken token = tokens.findByTokenHash(PasswordResetTokens.hash(rawToken.trim()))
                .orElseThrow(() -> new InvalidRequestException(INVALID_LINK_MESSAGE));

        // Consome o token em uma unica instrucao: so um dos pedidos simultaneos consegue usa-lo
        if (tokens.markUsed(token.getId(), now) == 0) {
            throw new InvalidRequestException(INVALID_LINK_MESSAGE);
        }

        User user = token.getUser();
        userService.changePassword(user, newPassword);
        tokens.invalidateActiveTokens(user.getId(), now);
    }

    private String buildEmailBody(String name, String link) {
        return "Olá, " + name + "!\n\n"
                + "Recebemos um pedido para redefinir a senha da sua conta no Clube Delivery.\n\n"
                + "Para criar uma nova senha, acesse o link abaixo. Ele vale por " + expirationMinutes
                + " minutos e só pode ser usado uma vez:\n\n"
                + link + "\n\n"
                + "Se você não fez esse pedido, ignore este e-mail: sua senha continua a mesma.\n\n"
                + "Equipe Clube Delivery";
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
