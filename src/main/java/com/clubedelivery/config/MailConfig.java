package com.clubedelivery.config;

import com.clubedelivery.service.BrevoEmailService;
import com.clubedelivery.service.EmailService;
import com.clubedelivery.service.LoggingEmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Escolhe o provedor de e-mail por configuracao: MAIL_PROVIDER=log (padrao, so registra) ou brevo (API HTTP).
@Slf4j
@Configuration
public class MailConfig {

    @Bean
    EmailService emailService(@Value("${app.mail.provider}") String provider,
                              @Value("${app.mail.api-key}") String apiKey,
                              @Value("${app.mail.from-email}") String fromEmail,
                              @Value("${app.mail.from-name}") String fromName) {
        if ("brevo".equalsIgnoreCase(provider.trim())) {
            if (apiKey.isBlank() || fromEmail.isBlank()) {
                throw new IllegalStateException(
                        "MAIL_PROVIDER=brevo exige MAIL_API_KEY e MAIL_FROM_EMAIL (remetente verificado no Brevo)");
            }
            log.info("E-mail: enviando pelo Brevo a partir de {}", fromEmail);
            return BrevoEmailService.create(apiKey.trim(), fromEmail.trim(), fromName);
        }
        log.warn("E-mail: MAIL_PROVIDER={} -> os e-mails serão apenas registrados no log (use 'brevo' em produção)", provider);
        return new LoggingEmailService();
    }

    // Executor proprio (threads virtuais) para o envio nao atrasar nem alterar o tempo de resposta da API.
    @Bean(destroyMethod = "close")
    ExecutorService emailExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
