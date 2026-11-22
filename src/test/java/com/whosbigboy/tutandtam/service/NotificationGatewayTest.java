package com.whosbigboy.tutandtam.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationGatewayTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void send_postsEscapedJsonAndReturnsTrue() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        AtomicReference<String> secret = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/notify", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            secret.set(exchange.getRequestHeaders().getFirst("X-Bot-Secret"));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();

        NotificationGateway gateway = new NotificationGateway(url, "top-secret");
        boolean sent = gateway.send(new NotificationGateway.Notification("BROADCAST",
                "Строка с \"кавычками\" и переносом\nвторая строка", List.of("123", "456"),
                List.of("m@example.com", "o@example.com"), "Тема"));

        assertThat(sent).isTrue();
        assertThat(secret.get()).isEqualTo("top-secret");
        assertThat(received.get())
                .contains("\"kind\":\"BROADCAST\"")
                .contains("\\\"кавычками\\\"")
                .contains("\\nвторая строка")
                .contains("\"chatIds\":[\"123\",\"456\"]")
                .contains("\"emails\":[\"m@example.com\",\"o@example.com\"]")
                .contains("\"subject\":\"Тема\"")
                .doesNotContain("\"email\":");
    }

    @Test
    void send_returnsFalseWhenBotUnavailable() {
        NotificationGateway gateway = new NotificationGateway("http://127.0.0.1:9", "");
        assertThat(gateway.send(new NotificationGateway.Notification("REMINDER", "text",
                List.of("1"), List.of(), null))).isFalse();
    }

    @Test
    void send_isNoopWhenDisabled() {
        NotificationGateway gateway = new NotificationGateway("", "");
        assertThat(gateway.isEnabled()).isFalse();
        assertThat(gateway.send(new NotificationGateway.Notification("REMINDER", "text",
                List.of("1"), List.of("manager@example.com"), "subject"))).isFalse();
    }
}
