package com.clubedelivery.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

// Troca o envio real de e-mail pela caixa de entrada em memoria (os testes nunca enviam e-mail de verdade).
@TestConfiguration(proxyBeanMethods = false)
public class TestMailConfig {

    @Bean
    @Primary
    CapturingEmailService capturingEmailService() {
        return new CapturingEmailService();
    }
}
