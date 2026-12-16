package com.clubedelivery.integration;

import com.clubedelivery.service.EmailService;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "Caixa de entrada" dos testes: guarda os e-mails em memoria em vez de envia-los. */
public class CapturingEmailService implements EmailService {

    public record SentEmail(String to, String name, String subject, String body) {

        /** Extrai o token do link de redefinicao presente no texto do e-mail. */
        public String resetToken() {
            Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body);
            if (!matcher.find()) {
                throw new AssertionError("O e-mail não contém um link com token:\n" + body);
            }
            return matcher.group(1);
        }
    }

    private final List<SentEmail> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String toEmail, String toName, String subject, String textBody) {
        sent.add(new SentEmail(toEmail, toName, subject, textBody));
    }

    public List<SentEmail> sentTo(String email) {
        return sent.stream().filter(e -> e.to().equalsIgnoreCase(email)).toList();
    }

    /** O envio e assincrono: espera (ate o limite) que cheguem pelo menos {@code count} e-mails para o endereco. */
    public List<SentEmail> awaitEmails(String email, int count, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            List<SentEmail> found = sentTo(email);
            if (found.size() >= count) {
                return found;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Esperava " + count + " e-mail(s) para " + email + " mas chegaram " + sentTo(email).size());
    }
}
