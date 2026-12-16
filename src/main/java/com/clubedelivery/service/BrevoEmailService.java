package com.clubedelivery.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// Envia e-mails pela API HTTP do Brevo (POST https://api.brevo.com/v3/smtp/email).
// Usa HTTPS (porta 443): o plano gratuito do Render bloqueia SMTP (portas 25, 465 e 587).
// Sem dependencias alem do JDK, de proposito: o JSON e montado a mao com escape correto.
public class BrevoEmailService implements EmailService {

    static final String DEFAULT_ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final String endpoint;
    private final String apiKey;
    private final String fromEmail;
    private final String fromName;
    private final HttpClient client;

    public BrevoEmailService(String endpoint, String apiKey, String fromEmail, String fromName, HttpClient client) {
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        this.fromEmail = fromEmail;
        this.fromName = fromName;
        this.client = client;
    }

    public static BrevoEmailService create(String apiKey, String fromEmail, String fromName) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return new BrevoEmailService(DEFAULT_ENDPOINT, apiKey, fromEmail, fromName, client);
    }

    @Override
    public void send(String toEmail, String toName, String subject, String textBody) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        buildPayload(fromName, fromEmail, toEmail, toName, subject, textBody), StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new EmailDeliveryException("O Brevo respondeu HTTP " + response.statusCode()
                        + ": " + truncate(response.body()));
            }
        } catch (IOException e) {
            String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            throw new EmailDeliveryException("Falha de rede ao chamar o Brevo: " + detail, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EmailDeliveryException("Envio de e-mail interrompido", e);
        }
    }

    static String buildPayload(String fromName, String fromEmail, String toEmail, String toName,
                               String subject, String textBody) {
        StringBuilder json = new StringBuilder(256);
        json.append("{\"sender\":{\"name\":").append(quote(fromName))
                .append(",\"email\":").append(quote(fromEmail)).append("},")
                .append("\"to\":[{\"email\":").append(quote(toEmail));
        if (toName != null && !toName.isBlank()) {
            json.append(",\"name\":").append(quote(toName));
        }
        json.append("}],\"subject\":").append(quote(subject))
                .append(",\"textContent\":").append(quote(textBody))
                .append('}');
        return json.toString();
    }

    // Literal de texto JSON: aspas, barra invertida e caracteres de controle escapados.
    static String quote(String value) {
        StringBuilder out = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }
}
