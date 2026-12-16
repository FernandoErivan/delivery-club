package com.clubedelivery.service;

import lombok.extern.slf4j.Slf4j;

// "Envio" de desenvolvimento: apenas registra o e-mail no log (nada sai da maquina).
// Atencao: o texto inclui o link de redefinicao, entao NAO use este modo em producao.
@Slf4j
public class LoggingEmailService implements EmailService {

    @Override
    public void send(String toEmail, String toName, String subject, String textBody) {
        log.info("[E-MAIL NÃO ENVIADO: MAIL_PROVIDER=log] Para: {} | Assunto: {}\n{}", toEmail, subject, textBody);
    }
}
