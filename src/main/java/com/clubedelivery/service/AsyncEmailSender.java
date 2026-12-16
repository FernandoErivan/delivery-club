package com.clubedelivery.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;

// Envia o e-mail em segundo plano. Assim a resposta da API demora o mesmo tempo exista a conta ou nao
// (evita descobrir quais e-mails estao cadastrados) e uma falha do provedor nunca derruba a requisicao.
@Slf4j
@Component
public class AsyncEmailSender {

    private final EmailService emailService;
    private final ExecutorService executor;

    public AsyncEmailSender(EmailService emailService, @Qualifier("emailExecutor") ExecutorService executor) {
        this.emailService = emailService;
        this.executor = executor;
    }

    public void sendAsync(String toEmail, String toName, String subject, String textBody) {
        executor.execute(() -> {
            try {
                emailService.send(toEmail, toName, subject, textBody);
            } catch (Exception e) {
                // Nunca registra o corpo (contem o link com o token)
                log.error("Falha ao enviar e-mail '{}' para {}: {}", subject, mask(toEmail), e.getMessage());
            }
        });
    }

    static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? "***" + email.substring(Math.max(at, 0)) : email.charAt(0) + "***" + email.substring(at);
    }
}
