package com.clubedelivery.service;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Testa o cliente HTTP contra um servidor local de verdade (sem rede e sem credenciais reais).
class BrevoEmailServiceTest {

    private HttpServer server;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> apiKey = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicInteger responseStatus = new AtomicInteger(201);
    private BrevoEmailService service;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/smtp/email", exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            apiKey.set(exchange.getRequestHeaders().getFirst("api-key"));
            contentType.set(exchange.getRequestHeaders().getFirst("content-type"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"message\":\"resposta\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus.get(), response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/v3/smtp/email";
        service = new BrevoEmailService(endpoint, "chave-secreta", "no-reply@clube.test",
                "Clube \"Delivery\"", HttpClient.newHttpClient());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void shouldPostTheMessageToTheBrevoEndpointWithTheApiKey() {
        service.send("ana@exemplo.com", "Ana", "Assunto", "Corpo");

        assertThat(method.get()).isEqualTo("POST");
        assertThat(path.get()).isEqualTo("/v3/smtp/email");
        assertThat(apiKey.get()).isEqualTo("chave-secreta");
        assertThat(contentType.get()).isEqualTo("application/json");
        assertThat((String) JsonPath.read(body.get(), "$.sender.email")).isEqualTo("no-reply@clube.test");
        assertThat((String) JsonPath.read(body.get(), "$.to[0].email")).isEqualTo("ana@exemplo.com");
        assertThat((String) JsonPath.read(body.get(), "$.subject")).isEqualTo("Assunto");
    }

    @Test
    void shouldEscapeQuotesNewlinesAccentsAndBackslashesWithoutCorruptingTheText() {
        String text = "Olá, João!\nLink: https://x.test/redefinir-senha?token=AbC_-123\n\t\"aspas\" e \\ barra e ação";

        service.send("ana@exemplo.com", "Ana \"A\" Souza", "Redefinição de senha", text);

        assertThat((String) JsonPath.read(body.get(), "$.textContent")).isEqualTo(text);
        assertThat((String) JsonPath.read(body.get(), "$.subject")).isEqualTo("Redefinição de senha");
        assertThat((String) JsonPath.read(body.get(), "$.to[0].name")).isEqualTo("Ana \"A\" Souza");
        assertThat((String) JsonPath.read(body.get(), "$.sender.name")).isEqualTo("Clube \"Delivery\"");
    }

    @Test
    void shouldOmitTheRecipientNameWhenThereIsNone() {
        service.send("ana@exemplo.com", null, "Assunto", "Corpo");

        assertThat(body.get()).doesNotContain("\"name\":\"null\"");
        assertThat((String) JsonPath.read(body.get(), "$.to[0].email")).isEqualTo("ana@exemplo.com");
    }

    @Test
    void shouldFailWhenTheProviderRejectsTheRequest() {
        responseStatus.set(401);

        assertThatThrownBy(() -> service.send("ana@exemplo.com", "Ana", "Assunto", "Corpo"))
                .isInstanceOf(EmailDeliveryException.class)
                .hasMessageContaining("401");
    }

    @Test
    void shouldFailWithAReadableMessageWhenTheProviderIsUnreachable() {
        server.stop(0);

        assertThatThrownBy(() -> service.send("ana@exemplo.com", "Ana", "Assunto", "Corpo"))
                .isInstanceOf(EmailDeliveryException.class)
                .hasMessageStartingWith("Falha de rede");
    }
}
