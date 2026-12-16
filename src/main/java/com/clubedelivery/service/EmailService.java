package com.clubedelivery.service;

// Envio de e-mail. A implementacao e escolhida por configuracao (MAIL_PROVIDER): "log" ou "brevo".
public interface EmailService {

    /**
     * @param toName pode ser nulo ou vazio
     * @throws EmailDeliveryException se o provedor recusar ou estiver inacessivel
     */
    void send(String toEmail, String toName, String subject, String textBody);
}
